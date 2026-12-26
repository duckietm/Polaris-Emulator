package polaris.hotel.livecam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.livecam.LivecamService.Admission;
import polaris.hotel.livecam.LivecamService.Request;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.Outgoing;

class LivecamServiceTest {

    private static final int OPEN_HEADER = 1;
    private static final int CONTENT_HEADER = 2;

    static final class FakeStage implements LivecamService.Stage {
        final int id;
        boolean showable = true;
        int loads;
        int keptLoaded;

        FakeStage(int id) {
            this.id = id;
        }

        @Override
        public void keepLoaded() {
            this.keptLoaded++;
        }

        @Override
        public int roomId() {
            return this.id;
        }

        @Override
        public String name() {
            return "Room " + this.id;
        }

        @Override
        public String ownerName() {
            return "owner";
        }

        @Override
        public int userCount() {
            return 3;
        }

        @Override
        public boolean mayBeShown() {
            return this.showable;
        }

        @Override
        public List<ServerMessage> openPackets() {
            return List.of(new ServerMessage(OPEN_HEADER));
        }

        @Override
        public List<ServerMessage> contentPackets() {
            return List.of(new ServerMessage(CONTENT_HEADER));
        }
    }

    static final class FakeHotel implements LivecamService.Hotel {
        LivecamSettings settings = new LivecamSettings(true, 30, 3, 2, 60, 180);
        final Map<Integer, FakeStage> rooms = new LinkedHashMap<>();
        long now = 1_000_000;

        @Override
        public LivecamSettings settings() {
            return this.settings;
        }

        @Override
        public List<Integer> listedRoomIds() {
            return new ArrayList<>(this.rooms.keySet());
        }

        @Override
        public LivecamService.Stage stage(int roomId) {
            FakeStage stage = this.rooms.get(roomId);
            if (stage != null) {
                stage.loads++;
            }
            return stage;
        }

        @Override
        public long nowMillis() {
            return this.now;
        }
    }

    static final class FakeViewer implements LivecamService.Viewer {
        final String visitor;
        final List<ServerMessage> received = new ArrayList<>();
        boolean closed;

        FakeViewer(String visitor) {
            this.visitor = visitor;
        }

        @Override
        public void send(ServerMessage message) {
            this.received.add(message);
        }

        @Override
        public void close() {
            this.closed = true;
        }

        @Override
        public String visitor() {
            return this.visitor;
        }

        List<Integer> headers() {
            return this.received.stream().map(ServerMessage::getHeader).toList();
        }

        /** The room id of the last status packet, or -1 when none came. */
        int lastStatusRoom() {
            for (int i = this.received.size() - 1; i >= 0; i--) {
                ServerMessage message = this.received.get(i);
                if (message.getHeader() == Outgoing.LivecamStatusComposer) {
                    ByteBuf frame = message.get();
                    try {
                        frame.skipBytes(6);
                        return frame.readInt();
                    } finally {
                        frame.release();
                    }
                }
            }
            return -1;
        }
    }

    private FakeHotel hotel;
    private LivecamService service;

    @BeforeEach
    void setUp() {
        this.hotel = new FakeHotel();
        this.hotel.rooms.put(10, new FakeStage(10));
        this.hotel.rooms.put(20, new FakeStage(20));
        this.hotel.rooms.put(30, new FakeStage(30));
        this.service = new LivecamService(this.hotel, new LivecamTickets());
    }

    private FakeViewer join(String visitor) {
        FakeViewer viewer = new FakeViewer(visitor);
        assertEquals(Admission.OK, this.service.admit(viewer, this.service.issueTicket(1)));
        this.service.welcome(viewer);
        return viewer;
    }

    private void watch(FakeViewer viewer, int roomId) {
        this.service.onRequest(viewer, Request.ENTER, roomId);
        this.service.onRequest(viewer, Request.CONTENTS, 0);
    }

    @Test
    void nothingIsIssuedOrLetInWhileTheLivecamIsOff() {
        String ticket = this.service.issueTicket(1);
        this.hotel.settings = LivecamSettings.DEFAULTS;

        assertNull(this.service.issueTicket(1));
        assertEquals(Admission.DISABLED, this.service.admit(new FakeViewer("a"), ticket));
        assertEquals(0, this.service.viewerCount());
    }

    @Test
    void aTicketLetsOneViewerInOnce() {
        String ticket = this.service.issueTicket(1);

        assertEquals(Admission.OK, this.service.admit(new FakeViewer("a"), ticket));
        assertEquals(Admission.BAD_TICKET, this.service.admit(new FakeViewer("b"), ticket));
        assertEquals(Admission.BAD_TICKET, this.service.admit(new FakeViewer("c"), "livecam.guessed"));
        assertEquals(Admission.BAD_TICKET, this.service.admit(new FakeViewer("d"), "nitro-user-sso"));
    }

    @Test
    void viewersAreCappedInTotalAndPerAddress() {
        join("a");
        join("a");
        assertEquals(
                Admission.TOO_MANY_FROM_VISITOR, this.service.admit(new FakeViewer("a"), this.service.issueTicket(1)));
        join("b");
        assertEquals(Admission.FULL, this.service.admit(new FakeViewer("c"), this.service.issueTicket(1)));
    }

    @Test
    void aNewViewerIsToldWhatIsOnAirAfterItsLogin() {
        FakeViewer viewer = new FakeViewer("a");
        this.service.admit(viewer, this.service.issueTicket(1));

        assertTrue(viewer.received.isEmpty(), "the login is confirmed first");
        this.service.welcome(viewer);
        assertEquals(10, viewer.lastStatusRoom());
        assertTrue(this.service.isOnAir(10));
    }

    @Test
    void theRoomOnAirIsSentOnceAndOnlyThatRoom() {
        FakeViewer viewer = join("a");
        viewer.received.clear();

        this.service.onRequest(viewer, Request.CONTENTS, 0);
        assertTrue(viewer.received.isEmpty(), "no contents before entering");
        this.service.onRequest(viewer, Request.ENTER, 20);
        assertTrue(viewer.received.isEmpty(), "only the room on air");

        this.service.onRequest(viewer, Request.ENTER, 10);
        this.service.onRequest(viewer, Request.ENTER, 10);
        this.service.onRequest(viewer, Request.CONTENTS, 0);
        this.service.onRequest(viewer, Request.CONTENTS, 0);
        assertEquals(List.of(OPEN_HEADER, CONTENT_HEADER), viewer.headers(), "once each per turn");
    }

    @Test
    void broadcastsReachOnlyViewersWatchingThatRoom() {
        FakeViewer watching = join("a");
        FakeViewer starting = join("b");
        this.watch(watching, 10);
        watching.received.clear();
        starting.received.clear();

        this.service.broadcast(10, new ServerMessage(99));
        this.service.broadcast(20, new ServerMessage(98));

        assertEquals(List.of(99), watching.headers());
        assertTrue(starting.received.isEmpty(), "not before it has the room's contents");
        assertFalse(this.service.isOnAir(20));
    }

    @Test
    void theOnlyRoomShownAgainKeepsItsViewersWatching() {
        this.hotel.rooms.remove(20);
        this.hotel.rooms.remove(30);
        FakeViewer viewer = join("a");
        this.watch(viewer, 10);

        this.hotel.now += 30_000L;
        this.service.tick();
        assertEquals(10, viewer.lastStatusRoom());
        viewer.received.clear();

        this.service.broadcast(10, new ServerMessage(99));
        assertEquals(List.of(99), viewer.headers(), "the client stays in the room and is not sent it again");
    }

    @Test
    void theRoomOnAirIsKeptLoadedWhileSomeoneWatches() {
        FakeViewer viewer = join("a");

        this.service.tick();
        this.service.tick();
        assertEquals(2, this.hotel.rooms.get(10).keptLoaded);
        assertEquals(0, this.hotel.rooms.get(20).keptLoaded);

        this.service.remove(viewer);
        this.service.tick();
        assertEquals(2, this.hotel.rooms.get(10).keptLoaded);
    }

    @Test
    void theOnlyRoomLoadedAnewIsEnteredAnew() {
        this.hotel.rooms.remove(20);
        this.hotel.rooms.remove(30);
        FakeViewer viewer = join("a");
        this.watch(viewer, 10);

        // The room unloaded; taking it again loads it as a new stage, with units and furni the viewer has not seen.
        this.hotel.rooms.get(10).showable = false;
        this.hotel.rooms.put(10, new FakeStage(10));
        this.service.tick();
        assertEquals(10, viewer.lastStatusRoom());
        viewer.received.clear();

        this.watch(viewer, 10);
        assertEquals(List.of(OPEN_HEADER, CONTENT_HEADER), viewer.headers());
    }

    @Test
    void theRoomsTakeTurnsAndEveryoneMovesTogether() {
        FakeViewer viewer = join("a");
        this.watch(viewer, 10);

        this.hotel.now += 29_000;
        this.service.tick();
        assertTrue(this.service.isOnAir(10));

        this.hotel.now += 1_000;
        this.service.tick();
        assertEquals(20, viewer.lastStatusRoom());
        viewer.received.clear();
        this.service.broadcast(20, new ServerMessage(99));
        assertTrue(viewer.received.isEmpty(), "the new room is watched only after entering it");

        this.watch(viewer, 20);
        this.hotel.now += 30_000;
        this.service.tick();
        this.hotel.now += 30_000;
        this.service.tick();
        assertEquals(10, viewer.lastStatusRoom(), "back to the first after the last");
    }

    @Test
    void aRoomThatMayNotBeShownIsSkippedOrTakenOffAirAtOnce() {
        this.hotel.rooms.get(20).showable = false;
        FakeViewer viewer = join("a");

        this.hotel.now += 30_000;
        this.service.tick();
        assertEquals(30, viewer.lastStatusRoom(), "a room with a password is skipped");

        this.hotel.rooms.get(30).showable = false;
        this.hotel.now += 1_000;
        this.service.tick();
        assertEquals(10, viewer.lastStatusRoom(), "taken off air on the next tick, not at the end of its turn");

        this.hotel.rooms.values().forEach(stage -> stage.showable = false);
        this.hotel.now += 30_000;
        this.service.tick();
        assertEquals(0, viewer.lastStatusRoom(), "nothing on air");
        assertFalse(this.service.isOnAir(10));
    }

    @Test
    void nothingIsLoadedWhileNobodyWatches() {
        FakeViewer viewer = join("a");
        this.service.remove(viewer);
        int loads = this.hotel.rooms.get(20).loads;

        this.hotel.now += 120_000;
        this.service.tick();

        assertFalse(this.service.isOnAir(10));
        assertEquals(loads, this.hotel.rooms.get(20).loads);
    }

    @Test
    void aViewerThatSendsTooMuchElseOrStaysTooLongIsClosed() {
        FakeViewer noisy = join("a");
        for (int i = 0; i <= LivecamService.MAX_IGNORED_PACKETS; i++) {
            this.service.onRequest(noisy, Request.OTHER, 0);
        }
        assertTrue(noisy.closed);
        assertFalse(this.service.isViewer(noisy));

        // The limit is per turn: a quiet client that sends a few packets each room is never closed.
        FakeViewer quiet = join("c");
        for (int turn = 0; turn < 3; turn++) {
            for (int i = 0; i < LivecamService.MAX_IGNORED_PACKETS; i++) {
                this.service.onRequest(quiet, Request.OTHER, 0);
            }
            this.hotel.now += 30_000L;
            this.service.tick();
        }
        assertFalse(quiet.closed);
        this.service.remove(quiet);

        FakeViewer stayer = join("b");
        this.hotel.now += 180 * 60_000L;
        this.service.tick();
        assertTrue(stayer.closed);
        assertEquals(0, this.service.viewerCount());
    }

    @Test
    void aViewerThatMissedTheStatusIsToldAgain() {
        FakeViewer viewer = join("a");
        viewer.received.clear();

        this.hotel.now += LivecamService.STATUS_REPEAT_MILLIS;
        this.service.tick();
        assertEquals(10, viewer.lastStatusRoom());

        this.watch(viewer, 10);
        viewer.received.clear();
        this.hotel.now += LivecamService.STATUS_REPEAT_MILLIS;
        this.service.tick();
        assertTrue(viewer.received.isEmpty(), "not while it watches");
    }

    @Test
    void turningTheLivecamOffClosesTheViewers() {
        FakeViewer viewer = join("a");
        this.hotel.settings = LivecamSettings.DEFAULTS;

        this.service.tick();

        assertTrue(viewer.closed);
        assertEquals(0, this.service.viewerCount());
    }

    @Test
    void theShowRuleNeverAllowsAPassword() {
        assertTrue(LivecamRoomStage.mayBeShown(polaris.hotel.rooms.RoomState.OPEN, false));
        assertTrue(LivecamRoomStage.mayBeShown(polaris.hotel.rooms.RoomState.LOCKED, true), "a public room");
        assertFalse(LivecamRoomStage.mayBeShown(polaris.hotel.rooms.RoomState.PASSWORD, true));
        assertFalse(LivecamRoomStage.mayBeShown(polaris.hotel.rooms.RoomState.LOCKED, false), "doorbell");
        assertFalse(LivecamRoomStage.mayBeShown(polaris.hotel.rooms.RoomState.INVISIBLE, false));
        assertFalse(LivecamRoomStage.mayBeShown(polaris.hotel.rooms.RoomState.FRIENDS_ONLY, false));
        assertFalse(LivecamRoomStage.mayBeShown(null, true));
    }
}
