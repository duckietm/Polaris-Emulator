package polaris.hotel.wired.leaderboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableLeaderboard;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.tick.WiredTickable;
import polaris.messages.outgoing.wired.WiredLeaderboardChunkComposer;
import polaris.messages.outgoing.wired.WiredLeaderboardSnapshotComposer;

/**
 * The leaderboard panels of one room, as the official client expects them: a snapshot of every
 * panel when a player enters and whenever a panel changes, and the chunks of 50 rows each player
 * subscribed to, sent again whenever their rows or the total change.
 *
 * <p>Row updates go out on the first look after a change, so a score shows within half a second (Habbo
 * collects them for up to ten). Chunks are only read again when the room's user variables changed (or a
 * panel did), a board that is slow to read waits longer before its next read, and a slow refresh catches
 * what the version misses (a renamed user, a new figure, a changed level-up box). Each chunk is read once
 * per pass however many players look at it, and only what differs from what a player was last sent goes
 * out. Everything runs under this service's lock: the tick and the subscribe requests both use it.
 *
 * <p>Panels are numbered from 1 in the order of their boxes, and every revision comes from one counter
 * for the whole room, as the official server numbers them.
 */
public final class WiredLeaderboardService implements WiredTickable {
    private static final Logger LOGGER = LoggerFactory.getLogger(WiredLeaderboardService.class);

    /** The tick service's ids are furni ids; this is not one, so it uses a seat no furni has. */
    private static final int SERVICE_ID = -8_000_000;
    /** How often the panels are looked at. */
    private static final int FLUSH_MS = 500;
    /** After a read the next one waits this many times as long as it took, so big boards stay cheap. */
    static final long READ_COST_FACTOR = 20;
    /** How often every subscribed chunk is read again even when no variable changed. */
    private static final int REFRESH_MS = 10_000;
    /** Panels per room; the client shows at most four. */
    static final int MAX_OVERLAYS = 4;
    /** Variables per panel; the client shows at most ten. */
    static final int MAX_CHOICES = 10;
    /** Chunks one subscription may name, and the highest index accepted. */
    static final int MAX_SUBSCRIBED_CHUNKS = 2;

    static final int MAX_CHUNK_INDEX = WiredLeaderboardQuery.MAX_FILTERED_HOLDERS;

    private final int roomId;
    private final Map<Integer, Revision> revisions = new HashMap<>();
    private final Map<Integer, Map<Integer, Subscription>> subscriptions = new HashMap<>();
    private List<Panel> panels = List.of();
    private String snapshotSignature = "";
    private long changeVersion = -1;
    private long lastRefreshMs;
    private long nextReadNanos = System.nanoTime();
    /** The connection each subscriber's rows were last sent on. */
    private final Map<Integer, GameClient> connections = new HashMap<>();
    // Habbo counts one revision per room from 1, so the first saved board shows revision 2 (AIR WIN63-202610201032).
    private int roomRevision = 1;

    public WiredLeaderboardService(int roomId) {
        this.roomId = roomId;
    }

    @Override
    public void onWiredTick(Room room, long tickCount, int tickIntervalMs) {
        int ticksPerFlush = Math.max(1, FLUSH_MS / Math.max(1, tickIntervalMs));
        if (tickCount % ticksPerFlush != 0) return;

        try {
            this.flush(room);
        } catch (Exception e) {
            LOGGER.error("Wired leaderboard flush failed in room {}", this.roomId, e);
        }
    }

    @Override
    public void resetTimer() {}

    @Override
    public int getId() {
        return SERVICE_ID - this.roomId;
    }

    @Override
    public int getRoomId() {
        return this.roomId;
    }

    /** One pass: the panels, then the chunks that changed. */
    synchronized void flush(Room room) {
        if (room == null) return;

        boolean panelsChanged = this.refreshPanels(room);
        if (panelsChanged) {
            WiredLeaderboardSnapshotComposer snapshot = new WiredLeaderboardSnapshotComposer(this.descriptors());
            for (User user : room.getUsers()) {
                if (user != null && user.getClient() != null) user.getClient().sendResponse(snapshot);
            }
        }

        this.dropStaleSubscriptions(room);
        if (this.panels.isEmpty() && this.subscriptions.isEmpty()) {
            WiredLeaderboardSupport.release(room, this);
            return;
        }

        boolean reconnected = this.restartReconnected(room);
        long now = System.currentTimeMillis();
        long startedNanos = System.nanoTime();
        boolean atOnce = panelsChanged || reconnected;
        if (!atOnce && startedNanos - this.nextReadNanos < 0) return;

        long version = room.getUserVariableManager().getChangeVersion();
        boolean refresh = now - this.lastRefreshMs >= REFRESH_MS;
        if (!atOnce && !refresh && version == this.changeVersion) return;

        this.changeVersion = version;
        if (refresh) this.lastRefreshMs = now;
        this.pushChunks(room);

        long finishedNanos = System.nanoTime();
        this.nextReadNanos = finishedNanos + (finishedNanos - startedNanos) * READ_COST_FACTOR;
    }

    /**
     * A subscriber whose connection was replaced while they stayed in the room missed what was sent in between: they
     * get the panels again and every row they look at. True when there was one.
     */
    private boolean restartReconnected(Room room) {
        this.connections.keySet().retainAll(this.subscriptions.keySet());
        boolean restarted = false;
        for (Map.Entry<Integer, Map<Integer, Subscription>> entry : this.subscriptions.entrySet()) {
            User user = room.getUser(entry.getKey());
            GameClient client = user != null ? user.getClient() : null;
            if (client == null) continue;

            GameClient previous = this.connections.put(entry.getKey(), client);
            if (previous == null || previous == client) continue;

            client.sendResponse(new WiredLeaderboardSnapshotComposer(this.descriptors()));
            for (Subscription subscription : entry.getValue().values()) {
                subscription.sent().clear();
            }
            restarted = true;
        }
        return restarted;
    }

    /** A player entered: they start without subscriptions and get every panel. */
    synchronized void hello(Room room, User user) {
        this.refreshPanels(room);
        this.subscriptions.remove(user.getUserInfo().getId());
        this.connections.remove(user.getUserInfo().getId());
        user.getClient().sendResponse(new WiredLeaderboardSnapshotComposer(this.descriptors()));
    }

    /**
     * A player's chunks of one panel, replacing what they had for it. A request for a panel that is
     * gone, an old revision or a variable the panel does not offer is dropped, as the official server
     * does; the client asks again once it has the new snapshot. The variable is the panel's by the
     * box it names, whatever form of its id the client sent; the chunks echo the id it sent.
     */
    synchronized void subscribe(
            Room room, User user, int overlayId, int revision, String requestedId, int[] chunkIndices) {
        if (user.getClient() == null || !isValidChunkSet(chunkIndices) || requestedId == null) return;

        Panel panel = this.panel(overlayId);
        String variableId = panel != null ? panel.descriptor().choiceId(requestedId) : null;
        if (panel == null || panel.descriptor().revision() != revision || variableId == null) {
            return;
        }

        int userId = user.getUserInfo().getId();
        Map<Integer, Subscription> current = this.subscriptions.get(userId);
        Subscription previous = (current != null) ? current.get(overlayId) : null;
        if (previous != null
                && previous.revision() == revision
                && previous.variableId().equals(variableId)
                && previous.sentId().equals(requestedId)
                && Arrays.equals(previous.chunks(), chunkIndices)) {
            return;
        }

        Subscription subscription = new Subscription(revision, variableId, requestedId, chunkIndices.clone());
        this.subscriptions.computeIfAbsent(userId, _ -> new HashMap<>()).put(overlayId, subscription);
        this.connections.putIfAbsent(userId, user.getClient());

        for (int chunkIndex : subscription.chunks()) {
            WiredLeaderboardChunk chunk = WiredLeaderboardQuery.chunk(room, panel.config(), variableId, chunkIndex);
            subscription.sent().put(chunkIndex, chunk.toString());
            user.getClient().sendResponse(new WiredLeaderboardChunkComposer(overlayId, revision, requestedId, chunk));
        }
    }

    /** Chunk sets the client sends: one or two distinct indices, ascending. */
    static boolean isValidChunkSet(int[] chunkIndices) {
        if (chunkIndices == null || chunkIndices.length == 0 || chunkIndices.length > MAX_SUBSCRIBED_CHUNKS) {
            return false;
        }
        for (int i = 0; i < chunkIndices.length; i++) {
            if (chunkIndices[i] < 0 || chunkIndices[i] > MAX_CHUNK_INDEX) return false;
            if (i > 0 && chunkIndices[i] <= chunkIndices[i - 1]) return false;
        }
        return true;
    }

    /** Reads the room's panels again; true when what the client is told about them changed. */
    private boolean refreshPanels(Room room) {
        List<Panel> next = new ArrayList<>();
        for (WiredExtraVariableLeaderboard box : boxes(room)) {
            int overlayId = next.size() + 1;
            WiredLeaderboardConfig config = box.getConfig();
            List<WiredLeaderboardDescriptor.Choice> choices = new ArrayList<>();
            for (InteractionWiredExtra variable : box.getRankedVariables(room)) {
                if (choices.size() >= MAX_CHOICES) break;
                String id = WiredLeaderboardCodec.userVariableId(Integer.toString(variable.getId()));
                String name = config.displayOverrides().get(id);
                choices.add(new WiredLeaderboardDescriptor.Choice(
                        id,
                        name != null
                                ? name
                                : WiredLeaderboardCodec.suggest(WiredExtraVariableLeaderboard.nameOf(variable))));
            }
            String defaultVariableId = choices.isEmpty()
                    ? WiredLeaderboardCodec.NULL_VARIABLE_ID
                    : choices.getFirst().variableId();
            int revision = this.revisionOf(overlayId, box.getId(), semanticKey(config, choices));
            next.add(new Panel(
                    config,
                    new WiredLeaderboardDescriptor(
                            overlayId,
                            revision,
                            config.title(),
                            config.description(),
                            config.tileX(),
                            config.tileY(),
                            config.offsetX(),
                            config.altitude(),
                            config.sortMode(),
                            config.columns(),
                            choices,
                            defaultVariableId,
                            config.pageSizeOption())));
        }
        this.panels = List.copyOf(next);
        String signature = this.descriptors().toString();
        if (signature.equals(this.snapshotSignature)) return false;

        this.snapshotSignature = signature;
        return true;
    }

    /**
     * The panel's revision, taken from the room's counter when what it ranks (sort, filter, variables)
     * changed or another box now shows as this panel, so a client never keeps an older panel's rows.
     */
    private int revisionOf(int overlayId, int boxId, String semanticKey) {
        Revision known = this.revisions.get(overlayId);
        if (known != null && known.boxId() == boxId && known.semanticKey().equals(semanticKey)) {
            return known.revision();
        }

        int revision = ++this.roomRevision;
        this.revisions.put(overlayId, new Revision(boxId, semanticKey, revision));
        return revision;
    }

    static String semanticKey(WiredLeaderboardConfig config, List<WiredLeaderboardDescriptor.Choice> choices) {
        StringBuilder key = new StringBuilder();
        key.append(config.sortMode())
                .append('|')
                .append(config.filterEnabled())
                .append('|')
                .append(config.compareEnabled())
                .append('|')
                .append(config.operandKind())
                .append('|')
                .append(config.filterVariableId())
                .append('|')
                .append(config.operandVariableId())
                .append('|')
                .append(config.comparisonLiteral());
        for (WiredLeaderboardDescriptor.Choice choice : choices) {
            key.append('|').append(choice.variableId());
        }
        return key.toString();
    }

    /** Players who left, and subscriptions to panels that are gone or changed meaning. */
    private void dropStaleSubscriptions(Room room) {
        this.subscriptions.entrySet().removeIf(entry -> {
            if (room.getUser(entry.getKey()) == null) return true;

            entry.getValue().entrySet().removeIf(overlay -> {
                Panel panel = this.panel(overlay.getKey());
                return panel == null
                        || panel.descriptor().revision() != overlay.getValue().revision()
                        || !panel.descriptor().offers(overlay.getValue().variableId());
            });
            return entry.getValue().isEmpty();
        });
    }

    /** Every subscribed chunk whose rows or total differ from what its player was last sent. */
    private void pushChunks(Room room) {
        Map<String, WiredLeaderboardChunk> read = new HashMap<>();
        for (Map.Entry<Integer, Map<Integer, Subscription>> entry : this.subscriptions.entrySet()) {
            User user = room.getUser(entry.getKey());
            if (user == null || user.getClient() == null) continue;

            for (Map.Entry<Integer, Subscription> overlay : entry.getValue().entrySet()) {
                Panel panel = this.panel(overlay.getKey());
                Subscription subscription = overlay.getValue();
                if (panel == null) continue;

                for (int chunkIndex : subscription.chunks()) {
                    WiredLeaderboardChunk chunk = read.computeIfAbsent(
                            overlay.getKey() + "|" + subscription.variableId() + "|" + chunkIndex,
                            _ -> WiredLeaderboardQuery.chunk(
                                    room, panel.config(), subscription.variableId(), chunkIndex));
                    String signature = chunk.toString();
                    if (signature.equals(subscription.sent().get(chunkIndex))) continue;

                    subscription.sent().put(chunkIndex, signature);
                    user.getClient()
                            .sendResponse(new WiredLeaderboardChunkComposer(
                                    overlay.getKey(), subscription.revision(), subscription.sentId(), chunk));
                }
            }
        }
    }

    private Panel panel(int overlayId) {
        for (Panel panel : this.panels) {
            if (panel.descriptor().overlayId() == overlayId) return panel;
        }
        return null;
    }

    List<WiredLeaderboardDescriptor> descriptors() {
        List<WiredLeaderboardDescriptor> descriptors = new ArrayList<>(this.panels.size());
        for (Panel panel : this.panels) descriptors.add(panel.descriptor());
        return descriptors;
    }

    /** The panel number a box shows as (from 1), or 0 when it is not shown. */
    static int overlayIdOf(Room room, WiredExtraVariableLeaderboard box) {
        return boxes(room).indexOf(box) + 1;
    }

    /** The room's configured leaderboard boxes, oldest first, at most four. */
    static List<WiredExtraVariableLeaderboard> boxes(Room room) {
        List<WiredExtraVariableLeaderboard> boxes = new ArrayList<>();
        if (room.getRoomSpecialTypes() == null) return boxes;

        for (InteractionWiredExtra extra : room.getRoomSpecialTypes().getExtras()) {
            if (extra instanceof WiredExtraVariableLeaderboard box && box.isPublished()) boxes.add(box);
        }
        boxes.sort(Comparator.comparingInt(WiredExtraVariableLeaderboard::getId));
        return boxes.size() > MAX_OVERLAYS ? new ArrayList<>(boxes.subList(0, MAX_OVERLAYS)) : boxes;
    }

    private record Panel(WiredLeaderboardConfig config, WiredLeaderboardDescriptor descriptor) {}

    private record Revision(int boxId, String semanticKey, int revision) {}

    /** {@code variableId} is the panel's id of the variable, {@code sentId} the form the client asked by. */
    private record Subscription(
            int revision, String variableId, String sentId, int[] chunks, Map<Integer, String> sent) {
        Subscription(int revision, String variableId, String sentId, int[] chunks) {
            this(revision, variableId, sentId, chunks, new LinkedHashMap<>());
        }

        @Override
        public String toString() {
            return this.variableId + Arrays.toString(this.chunks);
        }
    }
}
