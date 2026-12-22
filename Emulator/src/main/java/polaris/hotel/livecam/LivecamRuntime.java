package polaris.hotel.livecam;

import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.Incoming;
import polaris.messages.outgoing.handshake.SecureLoginOKComposer;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;
import polaris.messages.outgoing.rooms.users.RoomUsersComposer;
import polaris.networking.gameserver.GameServerAttributes;
import polaris.threading.ThreadPooling;

/**
 * Where the livecam meets the running hotel: the login, the packet gate, the room broadcasts and the setup.
 * Every hook does nothing while nobody watches (one int comparison per room broadcast).
 */
public final class LivecamRuntime {

    private static final Logger LOGGER = LoggerFactory.getLogger(LivecamRuntime.class);

    static final AttributeKey<ClientViewer> VIEWER = AttributeKey.valueOf("LivecamViewer");

    private LivecamRuntime() {}

    /** The running hotel's livecam, or null before the hotel is up. */
    public static LivecamService service() {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment != null ? environment.getLivecamService() : null;
    }

    /** The livecam of the running hotel, ticking once a second. */
    public static LivecamService live() {
        LivecamService service = new LivecamService(new LiveHotel(), new LivecamTickets());
        ThreadPooling threading = WiredPlatform.threading();
        if (threading != null) {
            service.attachTicker(
                    threading.getService().scheduleAtFixedRate(() -> tickSafely(service), 1, 1, TimeUnit.SECONDS));
        }
        return service;
    }

    private static void tickSafely(LivecamService service) {
        try {
            service.tick();
        } catch (RuntimeException exception) {
            LOGGER.warn("[livecam] tick failed", exception);
        }
    }

    // ---- login -----------------------------------------------------------------------------------------------------

    /** Whether the login ticket is a livecam ticket; such a ticket never logs a user in. */
    public static boolean isLivecamTicket(String ticket) {
        return LivecamTickets.isLivecamTicket(ticket);
    }

    /**
     * Logs a connection in as a livecam viewer. Returns the admission; on anything but OK the caller counts a
     * failed login (for a bad ticket) and closes the connection.
     */
    public static LivecamService.Admission login(GameClient client, String ticket) {
        LivecamService service = service();
        if (service == null || client == null || client.getChannel() == null) {
            return LivecamService.Admission.DISABLED;
        }
        Channel channel = client.getChannel();
        ClientViewer viewer = new ClientViewer(client);
        LivecamService.Admission admission = service.admit(viewer, ticket);
        if (admission != LivecamService.Admission.OK) {
            return admission;
        }
        channel.attr(VIEWER).set(viewer);
        channel.closeFuture().addListener(_ -> service.remove(viewer));
        client.sendResponse(new SecureLoginOKComposer());
        service.welcome(viewer);
        return admission;
    }

    // ---- packets from a viewer -------------------------------------------------------------------------------------

    /**
     * Takes every packet of a livecam viewer: entering the room on air and asking for its contents are answered,
     * everything else is ignored. Returns false for a normal connection, which goes on as usual.
     */
    public static boolean intercept(GameClient client, ClientMessage packet) {
        if (client == null || client.getChannel() == null || packet == null) {
            return false;
        }
        ClientViewer viewer = client.getChannel().attr(VIEWER).get();
        if (viewer == null) {
            return false;
        }
        LivecamService service = service();
        if (service == null) {
            return true;
        }
        int header = packet.getMessageId();
        if (header == Incoming.PongEvent) {
            // The keep-alive answer, already seen by the idle handler: it is no noise.
            return true;
        }
        if (header == Incoming.RequestRoomLoadEvent) {
            service.onRequest(viewer, LivecamService.Request.ENTER, packet.readInt());
        } else if (header == Incoming.RequestRoomHeightmapEvent || header == Incoming.RequestHeightmapEvent) {
            service.onRequest(viewer, LivecamService.Request.CONTENTS, 0);
        } else {
            service.onRequest(viewer, LivecamService.Request.OTHER, 0);
        }
        return true;
    }

    // ---- what happens in the room on air ---------------------------------------------------------------------------

    /** A room broadcast: passed on to the viewers, with chat turned into gibberish and whispers left out. */
    public static void roomBroadcast(Room room, ServerMessage message) {
        LivecamService service = onAirService(room);
        if (service == null || message == null) {
            return;
        }
        if (LivecamChat.isChat(message.getHeader())) {
            service.broadcast(room.getId(), LivecamChat.scramble(message));
        } else {
            service.broadcast(room.getId(), message);
        }
    }

    /** A user's talk or shout, which is sent user by user and not as a room broadcast. */
    public static void roomChat(Room room, ServerMessage message) {
        LivecamService service = onAirService(room);
        if (service != null && message != null) {
            service.broadcast(room.getId(), LivecamChat.scramble(message));
        }
    }

    /** A user entered: viewers see them come in, as the users already in the room do. */
    public static void userEntered(Room room, User user) {
        LivecamService service = onAirService(room);
        if (service == null
                || user == null
                || user.getRoomUnit() == null
                || user.getRoomUnit().isInvisible()) {
            return;
        }
        service.broadcast(room.getId(), new RoomUsersComposer(user).compose());
        service.broadcast(room.getId(), new RoomUserStatusComposer(user.getRoomUnit()).compose());
    }

    private static LivecamService onAirService(Room room) {
        if (room == null) {
            return null;
        }
        LivecamService service = service();
        return service != null && service.isOnAir(room.getId()) ? service : null;
    }

    // ---- the running hotel -----------------------------------------------------------------------------------------

    /** A viewer's connection. */
    static final class ClientViewer implements LivecamService.Viewer {
        private final GameClient client;

        ClientViewer(GameClient client) {
            this.client = client;
        }

        @Override
        public void send(ServerMessage message) {
            if (message != null) {
                this.client.sendResponse(message);
            }
        }

        @Override
        public void close() {
            Channel channel = this.client.getChannel();
            if (channel != null) {
                channel.close();
            }
        }

        @Override
        public String visitor() {
            Channel channel = this.client.getChannel();
            if (channel == null) {
                return "";
            }
            String visitor = channel.attr(GameServerAttributes.VISITOR).get();
            if (visitor != null && !visitor.isEmpty()) {
                return visitor;
            }
            return channel.remoteAddress() != null ? channel.remoteAddress().toString() : "";
        }
    }

    private static final class LiveHotel implements LivecamService.Hotel {
        private final LivecamRoomStore store = LivecamRoomStore.jdbc(() -> {
            Database database = WiredPlatform.database();
            return database != null ? database.getDataSource() : null;
        });

        @Override
        public LivecamSettings settings() {
            return LivecamSettings.from(WiredPlatform.configuration());
        }

        @Override
        public List<Integer> listedRoomIds() {
            try {
                return this.store.listedRoomIds();
            } catch (SQLException exception) {
                LOGGER.warn("[livecam] could not read livecam_rooms", exception);
                return List.of();
            }
        }

        @Override
        public LivecamService.Stage stage(int roomId) {
            GameEnvironment environment = WiredPlatform.gameEnvironment();
            if (environment == null || environment.getRoomManager() == null) {
                return null;
            }
            Room room = environment.getRoomManager().loadRoom(roomId, true);
            return room != null ? new LivecamRoomStage(room) : null;
        }

        @Override
        public long nowMillis() {
            return System.currentTimeMillis();
        }
    }
}
