package polaris.hotel.gameclients;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.util.ReferenceCountUtil;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.crypto.PolarisEncryption;
import polaris.hotel.LatencyTracker;
import polaris.hotel.users.User;
import polaris.messages.PacketNames;
import polaris.messages.ServerMessage;
import polaris.messages.ServerMessageFrame;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.MessageComposer;
import polaris.monitoring.EmulatorNetworkStats;
import polaris.plugin.PluginManager;
import polaris.plugin.events.emulator.OutgoingPacketEvent;

public class GameClient {

    // Client-advertised WIRED extension protocol version. This negotiates packet
    // compatibility and is not a server-side feature flag.
    public static final int WIRED_FEATURE_PROTOCOL_VERSION = 1;

    // Bit 0 - the client understands per-furniture opacity updates.
    public static final int WIRED_FEATURE_OPACITY = 1;
    public static final int WIRED_FEATURE_MOVE_STYLE = 2;
    /** The move-style hint's overshoot and avatar jumps (header 5110, trailing fields). */
    public static final int WIRED_FEATURE_TRAJECTORY = 4;

    private static final int WIRED_FEATURE_KNOWN_MASK =
            WIRED_FEATURE_OPACITY | WIRED_FEATURE_MOVE_STYLE | WIRED_FEATURE_TRAJECTORY;

    private static final Logger LOGGER = LoggerFactory.getLogger(GameClient.class);

    private final Channel channel;
    private final PolarisEncryption encryption;
    private final LatencyTracker latencyTracker;

    private User user;
    private final AtomicBoolean disposed = new AtomicBoolean(false);
    private boolean handshakeFinished;
    private String machineId = "";
    private String ssoTicket = "";
    private final AtomicBoolean ssoTicketExchanged = new AtomicBoolean();
    private String releaseVersion = "";

    // These values are written during capability negotiation and read by packet
    // and executor threads afterwards.
    private volatile int wiredFeatureProtocolVersion;
    private volatile int wiredFeatureCapabilities;
    private final AtomicBoolean roomCaughtUp = new AtomicBoolean();

    public final ConcurrentHashMap<Integer, Integer> incomingPacketCounter = new ConcurrentHashMap<>(25);
    public final ConcurrentHashMap<Class<? extends MessageHandler>, Long> messageTimestamps = new ConcurrentHashMap<>();
    public final ConcurrentHashMap<String, Long> groupedMessageRateLimitDeadlines = new ConcurrentHashMap<>();
    public long lastPacketCounterCleared = Emulator.getIntUnixTimestamp();

    public GameClient(Channel channel) {
        this.channel = channel;
        this.encryption = Emulator.getCrypto().isEnabled()
                ? new PolarisEncryption(
                        Emulator.getCrypto().getExponent(),
                        Emulator.getCrypto().getModulus(),
                        Emulator.getCrypto().getPrivateExponent())
                : null;
        this.latencyTracker = new LatencyTracker();
    }

    public Channel getChannel() {
        return this.channel;
    }

    public PolarisEncryption getEncryption() {
        return encryption;
    }

    public LatencyTracker getLatencyTracker() {
        return latencyTracker;
    }

    public User getUser() {
        return this.user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    /** True the first time only: one connection resumes at most one session, so it catches up with its room once. */
    public boolean takeRoomCatchUp() {
        return this.roomCaughtUp.compareAndSet(false, true);
    }

    /** Stores only the WIRED capabilities understood by this emulator build. */
    public void setWiredFeatureCapabilities(int protocolVersion, int capabilities) {
        this.wiredFeatureProtocolVersion = Math.max(0, protocolVersion);
        this.wiredFeatureCapabilities = Math.max(0, capabilities) & WIRED_FEATURE_KNOWN_MASK;
    }

    /** Returns whether this client advertised the required protocol and capability bit. */
    public boolean supportsWiredFeature(int minimumProtocolVersion, int capability) {
        return minimumProtocolVersion > 0
                && capability > 0
                && this.wiredFeatureProtocolVersion >= minimumProtocolVersion
                && (this.wiredFeatureCapabilities & capability) == capability;
    }

    public boolean isHandshakeFinished() {
        return handshakeFinished;
    }

    public void setHandshakeFinished(boolean handshakeFinished) {
        this.handshakeFinished = handshakeFinished;
    }

    public String getMachineId() {
        return this.machineId;
    }

    public void setMachineId(String machineId) {
        if (machineId == null) {
            throw new RuntimeException("Cannot set machineID to NULL");
        }

        this.machineId = machineId;
    }

    public String getSsoTicket() {
        return this.ssoTicket;
    }

    /**
     * Claims the one exchange of this client's SSO ticket for an access token. The ticket is gone from
     * the database once the client logs in, and the token endpoint then finds it here: answering every
     * time turned a leaked ticket into unlimited access tokens.
     */
    public boolean claimSsoTicketExchange() {
        return this.ssoTicketExchanged.compareAndSet(false, true);
    }

    public void setSsoTicket(String ssoTicket) {
        this.ssoTicketExchanged.set(false);
        this.ssoTicket = ssoTicket != null ? ssoTicket : "";
    }

    public String getReleaseVersion() {
        return this.releaseVersion;
    }

    public void setReleaseVersion(String releaseVersion) {
        this.releaseVersion = releaseVersion != null ? releaseVersion : "";
    }

    public void sendResponse(MessageComposer composer) {
        this.sendResponse(composer.compose());
    }

    public void sendResponse(ServerMessage response) {
        if (this.channel.isOpen()) {
            if (response == null || response.getHeader() <= 0) {
                return;
            }

            PluginManager plugins = Emulator.getPluginManager();
            boolean eventsRegistered = plugins.isRegistered(OutgoingPacketEvent.class, false);
            response = this.applyOutgoingPacketEvent(response, plugins, eventsRegistered);
            if (response == null) {
                return;
            }

            this.writeResponse(response, !eventsRegistered, true);
            this.flushResponseWrites();
        }
    }

    public void sendResponses(ArrayList<ServerMessage> responses) {
        if (this.channel.isOpen()) {
            PluginManager plugins = Emulator.getPluginManager();
            boolean eventsRegistered = plugins.isRegistered(OutgoingPacketEvent.class, false);
            for (ServerMessage response : responses) {
                if (response == null || response.getHeader() <= 0) {
                    return;
                }

                response = this.applyOutgoingPacketEvent(response, plugins, eventsRegistered);
                if (response == null) {
                    continue;
                }

                this.writeResponse(response, !eventsRegistered, false);
            }

            this.flushResponseWrites();
        }
    }

    private ServerMessage applyOutgoingPacketEvent(
            ServerMessage response, PluginManager plugins, boolean eventsRegistered) {
        if (!eventsRegistered) {
            return response;
        }

        OutgoingPacketEvent event = new OutgoingPacketEvent(this.user, response.getComposer(), response);
        plugins.fireEvent(event);
        if (event.isCancelled()) {
            return null;
        }
        return event.hasCustomMessage() ? event.getCustomMessage() : response;
    }

    private void writeResponse(ServerMessage response, boolean sharedBroadcastAllowed, boolean useVoidPromise) {
        if (!sharedBroadcastAllowed || !ServerMessageFrame.isBroadcastPrepared(response)) {
            if (useVoidPromise) {
                this.channel.write(response, this.channel.voidPromise());
            } else {
                this.channel.write(response);
            }
            return;
        }

        ByteBuf frame = ServerMessageFrame.retainedDuplicate(response);
        try {
            EmulatorNetworkStats.recordOutgoing(frame.readableBytes());
            if (useVoidPromise) {
                this.channel.write(frame, this.channel.voidPromise());
            } else {
                this.channel.write(frame);
            }
        } catch (RuntimeException | Error exception) {
            ReferenceCountUtil.safeRelease(frame);
            throw exception;
        }
    }

    private void flushResponseWrites() {
        if (!GameClientFlushBatch.deferFlush(this.channel)) {
            this.channel.flush();
        }
    }

    public void sendKeepAlive() {
        if (this.channel != null && this.channel.isOpen()) {
            this.channel.writeAndFlush(new ServerMessage(PacketNames.KEEP_ALIVE_HEADER));
        }
    }

    public void dispose() {
        this.dispose(true);
    }

    public void dispose(boolean allowSessionResume) {
        if (!this.disposed.compareAndSet(false, true)) {
            return;
        }

        try {
            this.channel.close();

            if (this.user != null) {
                // Agisci sull'Habbo SOLO se è ancora attaccato a QUESTO client. Su un
                // reconnect veloce (drop Cloudflare → il client riconnette) l'Habbo può
                // essere già stato riassegnato alla NUOVA connessione (session resume):
                // in quel caso questo dispose della vecchia connessione NON deve
                // parcheggiarlo né disconnetterlo, altrimenti ucciderebbe la sessione
                // appena ripristinata (era la causa del "Bye"/kick al 2° reconnect).
                if (this.user.getClient() == this && this.user.isOnline()) {
                    // Try to park the user in the grace period instead of immediate disconnect
                    boolean parked = allowSessionResume
                            && SessionResumeManager.getInstance().parkUser(this.user, this.ssoTicket);

                    if (!parked) {
                        // No grace period configured — immediate disconnect as before
                        this.user.getUserInfo().setOnline(false);
                        this.user.disconnect();
                    }
                    // If parked, do NOT call disconnect() — the user stays in the room
                }

                this.user = null;
            }
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }
    }
}
