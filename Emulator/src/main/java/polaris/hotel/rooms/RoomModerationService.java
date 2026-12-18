package polaris.hotel.rooms;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.rooms.RoomEnterErrorComposer;

final class RoomModerationService {

    private final IntFunction<Room> rooms;
    private final IntFunction<User> onlineUsers;
    private final IntFunction<UserInfo> offlineUsers;
    private final IntSupplier unixTime;
    private final Consumer<RoomBan> banStore;
    private final BiConsumer<User, Room> leaveRoom;

    RoomModerationService(
            IntFunction<Room> rooms,
            IntFunction<User> onlineUsers,
            IntFunction<UserInfo> offlineUsers,
            IntSupplier unixTime,
            Consumer<RoomBan> banStore,
            BiConsumer<User, Room> leaveRoom) {
        this.rooms = rooms;
        this.onlineUsers = onlineUsers;
        this.offlineUsers = offlineUsers;
        this.unixTime = unixTime;
        this.banStore = banStore;
        this.leaveRoom = leaveRoom;
    }

    void banUser(User rights, int userId, int roomId, RoomManager.RoomBanTypes length) {
        Room room = this.rooms.apply(roomId);
        if (room == null) {
            return;
        }
        // The room's ban setting decides who may ban: holding rights was enough even with "owner only".
        if (rights != null && !room.getRightsManager().canBan(rights)) {
            return;
        }
        if (room.getOwnerId() == userId) {
            return;
        }

        User user = this.onlineUsers.apply(userId);
        String name = this.bannableUsername(userId, user);
        if (name.isEmpty()) {
            return;
        }

        RoomBan roomBan = new RoomBan(roomId, userId, name, banEnd(this.unixTime.getAsInt(), length.duration));
        // A shorter ban never replaces a longer one: an hour's ban over a permanent one ended both an hour later (the
        // unban deletes every row of the user).
        if (!outlasts(room.getBannedUsers(), roomBan)) {
            this.banStore.accept(roomBan);
            room.addRoomBan(roomBan);
        }

        if (user != null && user.getUserInfo().getCurrentRoom() == room) {
            // A full leave, as through the door: only taking them off the room's list kept the room as their
            // current one (chat, wired and furni still answered) and a horse they rode stayed taken.
            this.leaveRoom.accept(user, room);
            user.getClient().sendResponse(new RoomEnterErrorComposer(RoomEnterErrorComposer.ROOM_ERROR_BANNED));
        }
    }

    /** Whether the user's current ban in the room ends no earlier than the new one, so the new one adds nothing. */
    /**
     * The end of a ban that starts now. A permanent ban is ten years, and from January 2028 now plus ten years no
     * longer fits an int: the sum wrapped negative and the ban had ended before it began.
     */
    static int banEnd(int now, int duration) {
        return (int) Math.min(Integer.MAX_VALUE, (long) now + duration);
    }

    static boolean outlasts(Map<Integer, RoomBan> bans, RoomBan roomBan) {
        RoomBan current = bans == null ? null : bans.get(roomBan.userId);
        return current != null && current.endTimestamp >= roomBan.endTimestamp;
    }

    private String bannableUsername(int userId, User user) {
        if (user != null) {
            return user.hasPermission(Permission.ACC_UNKICKABLE)
                    ? ""
                    : user.getUserInfo().getUsername();
        }

        UserInfo info = this.offlineUsers.apply(userId);
        if (info == null || info.getRank().hasPermission(Permission.ACC_UNKICKABLE, false)) {
            return "";
        }
        return info.getUsername();
    }
}
