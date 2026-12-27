package polaris.messages.outgoing.rooms.items;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Something happened to a chest its owner asked to hear about:
 * {@code int chestId, int reason, string chestName, string actorName, int amount, int roomId}.
 *
 * <p>The window's notification switches were saved, sent and drawn from the start, and nothing on the
 * server ever read them — a whole panel of promises that did nothing. This is the message that makes
 * them mean something.
 *
 * <p>The chest's name travels with it because the notification is read somewhere else: the owner may
 * be in another room entirely, where "your chest" needs to say which one. The room it stands in comes last, 0 when it
 * is not known (any more), so the notification can lead there.
 */
public class ChestNotificationComposer extends MessageComposer {
    /** The chest just filled up. */
    public static final int REASON_FULL = 0;

    /** Somebody else put something in. */
    public static final int REASON_DONATION = 1;

    /** Somebody took something out. */
    public static final int REASON_WITHDRAW = 2;

    /** The last of it just left. */
    public static final int REASON_EMPTY = 3;

    /** A wired effect moved something. */
    public static final int REASON_WIRED = 4;

    private final int chestId;
    private final int reason;
    private final String chestName;
    private final String actorName;
    private final int amount;
    private final int roomId;

    public ChestNotificationComposer(int chestId, int reason, String chestName, String actorName, int amount) {
        this(chestId, reason, chestName, actorName, amount, 0);
    }

    public ChestNotificationComposer(
            int chestId, int reason, String chestName, String actorName, int amount, int roomId) {
        this.chestId = chestId;
        this.reason = reason;
        this.chestName = chestName;
        this.actorName = actorName;
        this.amount = amount;
        this.roomId = roomId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.ChestNotificationComposer);
        this.response.appendInt(BuildersClubItemIds.toWire(this.chestId));
        this.response.appendInt(this.reason);
        this.response.appendString(this.chestName == null ? "" : this.chestName);
        this.response.appendString(this.actorName == null ? "" : this.actorName);
        this.response.appendInt(this.amount);
        this.response.appendInt(this.roomId);
        return this.response;
    }
}
