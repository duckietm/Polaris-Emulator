package polaris.hotel.livecam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.livecam.LivecamStatusComposer;

/**
 * The hotel livecam: read-only viewers that watch one listed room at a time, all the same room, which changes
 * every {@link LivecamSettings#rotateSeconds()}.
 *
 * <p>A viewer is a connection that logged in with a one-time livecam ticket instead of a user ticket. It has no
 * user and no avatar; it may only enter the room on air and ask for that room's contents. Everything else it
 * sends is ignored, and a viewer that keeps sending other packets is closed. The room on air is checked again on
 * every tick, so a room that gets a password or a doorbell goes off air at once.
 */
public final class LivecamService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LivecamService.class);

    /** Packets a viewer may send in one turn besides entering and asking for the room; more than this closes it. */
    static final int MAX_IGNORED_PACKETS = 300;

    /** The connection of a viewer. */
    public interface Viewer {
        void send(ServerMessage message);

        void close();

        /** The address the connection counts against. */
        String visitor();
    }

    /** A room as the livecam sees it. */
    public interface Stage {
        int roomId();

        String name();

        String ownerName();

        int userCount();

        /** Whether the room may be shown right now: loaded, no password, open to everyone or a public room. */
        boolean mayBeShown();

        /** Keeps an empty room from unloading while it is watched; called every second it is on air. */
        default void keepLoaded() {}

        /** What a client is sent when it enters: the open packet, the model and the paint. */
        List<ServerMessage> openPackets();

        /** The room's contents: heightmaps, users, bots, pets, items and what they are doing. */
        List<ServerMessage> contentPackets();
    }

    /** What the livecam needs from the running hotel. */
    public interface Hotel {
        LivecamSettings settings();

        /** The listed room ids, in order; empty when they cannot be read. */
        List<Integer> listedRoomIds();

        /** The room, loaded if it was not, or null when it does not exist. */
        Stage stage(int roomId);

        long nowMillis();
    }

    /** Why a ticket was not let in. */
    public enum Admission {
        OK,
        DISABLED,
        BAD_TICKET,
        FULL,
        TOO_MANY_FROM_VISITOR
    }

    /** Requests a viewer may make. */
    public enum Request {
        ENTER,
        CONTENTS,
        OTHER
    }

    private static final class ViewerState {
        final int cmsUserId;
        final long joinedAtMillis;
        volatile int enteredRoomId;
        volatile int watchingRoomId;
        int ignoredPackets;
        long statusSentAtMillis;

        ViewerState(int cmsUserId, long joinedAtMillis) {
            this.cmsUserId = cmsUserId;
            this.joinedAtMillis = joinedAtMillis;
        }
    }

    private final Hotel hotel;
    private final LivecamTickets tickets;
    private final Map<Viewer, ViewerState> viewers = new ConcurrentHashMap<>();

    private Stage onAir;
    private long onAirUntilMillis;
    private int lastListedIndex = -1;
    private volatile int onAirRoomId;
    private ScheduledFuture<?> ticker;

    public LivecamService(Hotel hotel, LivecamTickets tickets) {
        this.hotel = Objects.requireNonNull(hotel, "hotel");
        this.tickets = Objects.requireNonNull(tickets, "tickets");
    }

    /** Keeps the task that calls {@link #tick()}, so {@link #dispose()} can stop it. */
    synchronized void attachTicker(ScheduledFuture<?> ticker) {
        this.ticker = ticker;
    }

    /** Stops the ticks and closes every viewer (hotel shutdown). */
    public synchronized void dispose() {
        if (this.ticker != null) {
            this.ticker.cancel(false);
            this.ticker = null;
        }
        for (Viewer viewer : new ArrayList<>(this.viewers.keySet())) {
            this.viewers.remove(viewer);
            viewer.close();
        }
        this.onAir = null;
        this.onAirRoomId = 0;
    }

    // ---- tickets and viewers --------------------------------------------------------------------------------------

    /** A ticket for the signed-in CMS user {@code cmsUserId}, or null when the livecam is off or too many wait. */
    public String issueTicket(int cmsUserId) {
        LivecamSettings settings = this.hotel.settings();
        if (!settings.enabled()) {
            return null;
        }
        return this.tickets.issue(cmsUserId, this.hotel.nowMillis(), settings.ticketTtlSeconds());
    }

    /** A viewer that has not entered the room on air is told again what is on air this often. */
    static final long STATUS_REPEAT_MILLIS = 5000L;

    /**
     * Lets a viewer in with its ticket. The ticket is used up either way. On {@link Admission#OK} the caller
     * confirms the login and then calls {@link #welcome}.
     */
    public synchronized Admission admit(Viewer viewer, String ticket) {
        LivecamSettings settings = this.hotel.settings();
        long now = this.hotel.nowMillis();
        int cmsUserId = this.tickets.consume(ticket, now);
        if (!settings.enabled()) {
            return Admission.DISABLED;
        }
        if (cmsUserId <= 0) {
            return Admission.BAD_TICKET;
        }
        if (this.viewers.size() >= settings.maxViewers()) {
            return Admission.FULL;
        }
        String visitor = viewer.visitor();
        long fromVisitor = this.viewers.keySet().stream()
                .filter(other -> Objects.equals(other.visitor(), visitor))
                .count();
        if (fromVisitor >= settings.maxViewersPerVisitor()) {
            return Admission.TOO_MANY_FROM_VISITOR;
        }
        if (this.onAir == null || !this.onAir.mayBeShown() || now >= this.onAirUntilMillis) {
            this.rotate(settings, now);
        }
        this.viewers.put(viewer, new ViewerState(cmsUserId, now));
        return Admission.OK;
    }

    /** Tells a viewer that was just let in what is on air. */
    public synchronized void welcome(Viewer viewer) {
        ViewerState state = this.viewers.get(viewer);
        if (state == null) {
            return;
        }
        long now = this.hotel.nowMillis();
        state.statusSentAtMillis = now;
        viewer.send(this.status(this.hotel.settings(), now));
    }

    public boolean isViewer(Viewer viewer) {
        return viewer != null && this.viewers.containsKey(viewer);
    }

    /** Forgets a viewer whose connection closed. */
    public void remove(Viewer viewer) {
        if (viewer != null) {
            this.viewers.remove(viewer);
        }
    }

    public int viewerCount() {
        return this.viewers.size();
    }

    /**
     * A packet from a viewer. Entering is answered only for the room on air, and only once per turn; the
     * contents only after that and only once. Anything else is ignored, and too much of it closes the viewer.
     */
    public synchronized void onRequest(Viewer viewer, Request request, int roomId) {
        ViewerState state = this.viewers.get(viewer);
        if (state == null) {
            return;
        }
        Stage stage = this.onAir;
        switch (request) {
            case ENTER -> {
                if (stage != null && roomId == stage.roomId() && state.enteredRoomId != roomId) {
                    state.enteredRoomId = roomId;
                    state.watchingRoomId = 0;
                    stage.openPackets().forEach(viewer::send);
                }
            }
            case CONTENTS -> {
                if (stage != null && state.enteredRoomId == stage.roomId() && state.watchingRoomId != stage.roomId()) {
                    stage.contentPackets().forEach(viewer::send);
                    state.watchingRoomId = stage.roomId();
                }
            }
            default -> {
                if (++state.ignoredPackets > MAX_IGNORED_PACKETS) {
                    this.viewers.remove(viewer);
                    viewer.close();
                }
            }
        }
    }

    // ---- what goes on air -----------------------------------------------------------------------------------------

    /**
     * Runs every second: closes viewers past their time, takes a room off air that may no longer be shown and
     * moves on when its turn is over. Nothing is loaded while nobody watches.
     */
    public synchronized void tick() {
        LivecamSettings settings = this.hotel.settings();
        long now = this.hotel.nowMillis();
        long maxWatchMillis = settings.maxWatchMinutes() * 60_000L;
        for (Map.Entry<Viewer, ViewerState> entry : new ArrayList<>(this.viewers.entrySet())) {
            if (!settings.enabled() || now - entry.getValue().joinedAtMillis >= maxWatchMillis) {
                this.viewers.remove(entry.getKey());
                entry.getKey().close();
            }
        }
        if (this.viewers.isEmpty()) {
            this.onAir = null;
            this.onAirRoomId = 0;
            return;
        }
        boolean stillShowable = this.onAir != null && this.onAir.mayBeShown();
        if (!stillShowable || now >= this.onAirUntilMillis) {
            this.rotate(settings, now);
            return;
        }
        this.onAir.keepLoaded();
        // A viewer that missed the status (it was still starting up) is told again.
        ServerMessage status = null;
        for (Map.Entry<Viewer, ViewerState> entry : this.viewers.entrySet()) {
            ViewerState state = entry.getValue();
            if (state.enteredRoomId != this.onAirRoomId && now - state.statusSentAtMillis >= STATUS_REPEAT_MILLIS) {
                if (status == null) {
                    status = this.status(settings, now);
                }
                state.statusSentAtMillis = now;
                entry.getKey().send(status);
            }
        }
    }

    private void rotate(LivecamSettings settings, long now) {
        // Asked before the next stage is taken: taking it loads the room again when it had unloaded.
        boolean stillWatchable = this.onAir != null && this.onAir.mayBeShown();
        List<Integer> listed = this.hotel.listedRoomIds();
        Stage next = null;
        for (int step = 1; step <= listed.size() && next == null; step++) {
            int index = Math.floorMod(this.lastListedIndex + step, listed.size());
            Stage candidate = this.hotel.stage(listed.get(index));
            if (candidate != null && candidate.mayBeShown()) {
                next = candidate;
                this.lastListedIndex = index;
            }
        }
        int previousRoomId = this.onAirRoomId;
        this.onAir = next;
        this.onAirRoomId = next != null ? next.roomId() : 0;
        // The same room again (the only one that may be shown): the viewers already watch it and do not enter again,
        // unless it was closed or unloaded in between.
        boolean sameRoom = stillWatchable && this.onAirRoomId != 0 && this.onAirRoomId == previousRoomId;
        this.onAirUntilMillis = now + settings.rotateSeconds() * 1000L;
        for (ViewerState state : this.viewers.values()) {
            if (!sameRoom) {
                state.enteredRoomId = 0;
                state.watchingRoomId = 0;
            }
            state.ignoredPackets = 0;
            state.statusSentAtMillis = now;
        }
        ServerMessage status = this.status(settings, now);
        for (Viewer viewer : this.viewers.keySet()) {
            viewer.send(status);
        }
        if (next == null && !listed.isEmpty()) {
            LOGGER.debug("[livecam] none of the {} listed rooms may be shown now", listed.size());
        }
    }

    private ServerMessage status(LivecamSettings settings, long now) {
        Stage stage = this.onAir;
        if (stage == null) {
            return new LivecamStatusComposer(0, "", "", 0, settings.rotateSeconds(), 0).compose();
        }
        int secondsLeft = (int) Math.max(0, (this.onAirUntilMillis - now + 999) / 1000);
        return new LivecamStatusComposer(
                        stage.roomId(),
                        stage.name(),
                        stage.ownerName(),
                        secondsLeft,
                        settings.rotateSeconds(),
                        stage.userCount())
                .compose();
    }

    // ---- what happens in the room on air --------------------------------------------------------------------------

    /** Whether the livecam shows {@code roomId} now; cheap, for every room broadcast. */
    public boolean isOnAir(int roomId) {
        return roomId > 0 && roomId == this.onAirRoomId;
    }

    /** Hands a room broadcast to the viewers watching that room. Chat must already be scrambled. */
    public void broadcast(int roomId, ServerMessage message) {
        if (message == null || !this.isOnAir(roomId)) {
            return;
        }
        for (Map.Entry<Viewer, ViewerState> entry : this.viewers.entrySet()) {
            if (entry.getValue().watchingRoomId == roomId) {
                entry.getKey().send(message);
            }
        }
    }
}
