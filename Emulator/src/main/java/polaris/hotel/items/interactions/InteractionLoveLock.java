package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Calendar;
import java.util.function.IntPredicate;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.rooms.items.lovelock.LoveLockFurniFinishedComposer;
import polaris.messages.outgoing.rooms.items.lovelock.LoveLockFurniFriendConfirmedComposer;
import polaris.messages.outgoing.rooms.items.lovelock.LoveLockFurniStartComposer;

public class InteractionLoveLock extends UserItem {
    static final String OWNER_SETTING = "hotel.lovelock.owner.required.enabled";

    public int userOneId;
    public int userTwoId;
    public boolean userOneConfirmed;
    public boolean userTwoConfirmed;

    private volatile boolean firstAnsweredAlone;

    public InteractionLoveLock(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionLoveLock(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void serializeExtradata(ServerMessage serverMessage) {
        serverMessage.appendInt(2 + (this.isLimited() ? 256 : 0));
        serverMessage.appendInt(6);

        String[] data = this.getExtradata().split("\t");

        if (data.length == 6) {
            serverMessage.appendString("1");
            serverMessage.appendString(data[1]);
            serverMessage.appendString(data[2]);
            serverMessage.appendString(data[3]);
            serverMessage.appendString(data[4]);
            serverMessage.appendString(data[5]);
        } else {
            serverMessage.appendString("0");
            serverMessage.appendString("");
            serverMessage.appendString("");
            serverMessage.appendString("");
            serverMessage.appendString("");
            serverMessage.appendString("");
        }

        super.serializeExtradata(serverMessage);
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        return false;
    }

    @Override
    public boolean isWalkable() {
        return false;
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        if (this.getExtradata().contains("\t")) return;

        if (client == null) return;

        if (!RoomLayout.tilesAdjecent(
                client.getUser().getRoomUnit().getCurrentLocation(),
                room.getLayout().getTile(this.getX(), this.getY()))) return;

        int userId = client.getUser().getUserInfo().getId();

        // A participant who left the room (or the hotel) without closing the dialog would hold the lock for good:
        // nobody else could start or join it until the room unloaded.
        int[] present = presentParticipants(this.userOneId, this.userTwoId, id -> room.getUser(id) != null);
        if (present[0] != this.userOneId) {
            this.resetSession();
        } else if (present[1] != this.userTwoId) {
            this.userTwoId = 0;
            this.userTwoConfirmed = false;
            // The first one said yes to the partner who left, not to whoever joins next.
            this.userOneConfirmed = false;
        }

        if (this.userOneId == 0) {
            this.userOneId = userId;
            client.sendResponse(new LoveLockFurniStartComposer(this, true));
            return;
        }

        if (this.userOneId == userId || this.userTwoId == userId) {
            boolean first = this.userOneId == userId;
            if (!(first ? this.userOneConfirmed : this.userTwoConfirmed)) {
                this.firstAnsweredAlone = false;
                client.sendResponse(new LoveLockFurniStartComposer(this, first));
                if (first ? this.userTwoConfirmed : this.userOneConfirmed) {
                    client.sendResponse(new LoveLockFurniFriendConfirmedComposer(this));
                }
            }
            return;
        }

        if (this.userTwoId == 0) {
            User first = room.getUser(this.userOneId);

            if (this.ownerIsMissing(this.userOneId, userId)) {
                client.getUser()
                        .whisperLocalizedOrDefault(
                                "furniture.lovelock.owner_required",
                                "You can only use this love lock together with its owner.",
                                RoomChatMessageBubbles.ALERT);
                return;
            }

            if (first != null) {
                this.userTwoId = userId;
                this.userOneConfirmed = false;
                client.sendResponse(new LoveLockFurniStartComposer(this, false));
                if (this.firstAnsweredAlone && first.getClient() != null) {
                    first.getClient().sendResponse(new LoveLockFurniStartComposer(this, true));
                }
                this.firstAnsweredAlone = false;
            }
        }
    }

    /** With {@link #OWNER_SETTING} on, the lock's owner has to be one of the two players. */
    private boolean ownerIsMissing(int userOneId, int userTwoId) {
        if (this.getUserId() == userOneId || this.getUserId() == userTwoId) return false;

        ConfigurationManager configuration = WiredPlatform.configuration();
        return configuration != null && configuration.getBoolean(OWNER_SETTING, false);
    }

    /**
     * The two participants with anyone no longer in the room dropped: when the first one is gone the whole session
     * is, since the second one only joined theirs.
     */
    static int[] presentParticipants(int userOneId, int userTwoId, IntPredicate inRoom) {
        if (userOneId != 0 && !inRoom.test(userOneId)) return new int[] {0, 0};
        if (userTwoId != 0 && !inRoom.test(userTwoId)) return new int[] {userOneId, 0};
        return new int[] {userOneId, userTwoId};
    }

    public void cancel(User user) {
        int partnerId = 0;

        if (this.userOneId == user.getUserInfo().getId()) {
            partnerId = this.userTwoId;
        } else if (this.userTwoId == user.getUserInfo().getId()) {
            partnerId = this.userOneId;
        }

        this.resetSession();

        Room room = user.getUserInfo().getCurrentRoom();
        if (room == null || partnerId <= 0) return;

        User partner = room.getUser(partnerId);
        if (partner != null && partner.getClient() != null) {
            partner.getClient().sendResponse(new LoveLockFurniFinishedComposer(this));
        }
    }

    /**
     * The first participant said yes before anyone joined, which closed their window (AIR). Their question comes back
     * once somebody joins, since that yes does not count.
     */
    public void answeredAlone() {
        this.firstAnsweredAlone = true;
    }

    public void resetSession() {
        this.firstAnsweredAlone = false;
        this.userOneId = 0;
        this.userTwoId = 0;
        this.userOneConfirmed = false;
        this.userTwoConfirmed = false;
    }

    public boolean lock(User userOne, User userTwo, Room room) {
        RoomTile tile = room.getLayout().getTile(this.getX(), this.getY());
        if (RoomLayout.tilesAdjecent(userOne.getRoomUnit().getCurrentLocation(), tile)
                && RoomLayout.tilesAdjecent(userTwo.getRoomUnit().getCurrentLocation(), tile)) {
            String data = "1";
            data += "\t";
            data += userOne.getUserInfo().getUsername();
            data += "\t";
            data += userTwo.getUserInfo().getUsername();
            data += "\t";
            data += userOne.getUserInfo().getLook();
            data += "\t";
            data += userTwo.getUserInfo().getLook();
            data += "\t";
            data += Calendar.getInstance().get(Calendar.DAY_OF_MONTH) + "-"
                    + (Calendar.getInstance().get(Calendar.MONTH) + 1) + "-"
                    + Calendar.getInstance().get(Calendar.YEAR);

            this.setExtradata(data);
            this.needsUpdate(true);
            Emulator.getThreading().run(this);
            room.updateItem(this);

            return true;
        }

        return false;
    }
}
