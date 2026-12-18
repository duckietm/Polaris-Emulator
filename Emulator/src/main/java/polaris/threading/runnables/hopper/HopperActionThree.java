package polaris.threading.runnables.hopper;

import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.interactions.InteractionCostumeHopper;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.rooms.RoomState;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;
import polaris.threading.ThreadPooling;
import polaris.threading.runnables.UserItemNewState;
import polaris.threading.runnables.teleport.TeleportEntryRules;

class HopperActionThree implements Runnable {
    private final UserItem teleportOne;
    private final Room room;
    private final GameClient client;
    private final int targetRoomId;
    private final int targetItemId;

    public HopperActionThree(UserItem teleportOne, Room room, GameClient client, int targetRoomId, int targetItemId) {
        this.teleportOne = teleportOne;
        this.room = room;
        this.client = client;
        this.targetRoomId = targetRoomId;
        this.targetItemId = targetItemId;
    }

    /**
     * Whether a hopper may take the user into {@code room}: open (a locked or password room only for those with
     * rights there or who may enter any room), not banned, and not full.
     */
    static boolean mayHopInto(User user, Room room) {
        boolean open = room.getState() == RoomState.OPEN
                || room.hasRights(user)
                || user.hasPermission(Permission.ACC_ANYROOMOWNER)
                || user.hasPermission(Permission.ACC_ENTERANYROOM);

        return open && TeleportEntryRules.mayEnter(user, room);
    }

    @Override
    public void run() {
        if (HopperGuard.userIn(this.client, this.room) == null) {
            HopperGuard.abort(this.teleportOne, this.room);
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        ThreadPooling threading = Emulator.getThreading();
        RoomManager roomManager = environment.getRoomManager();
        User user = this.client.getUser();
        Room targetRoom = this.room;

        if (this.teleportOne.getRoomId() != this.targetRoomId) {
            targetRoom = roomManager.loadRoom(this.targetRoomId);
            if (targetRoom != null && targetRoom.isPreLoaded()) targetRoom.loadData();
        }

        // Everything is checked before the user leaves: refused afterwards, they used to end up in no room.
        UserItem targetTeleport = targetRoom == null ? null : targetRoom.getUserItem(this.targetItemId);
        RoomTile targetTile = targetTeleport == null || targetRoom.getLayout() == null
                ? null
                : targetRoom.getLayout().getTile(targetTeleport.getX(), targetTeleport.getY());

        if (targetTile == null || (targetRoom != this.room && !mayHopInto(user, targetRoom))) {
            // The hopper opens again and the user steps out where they came in.
            this.teleportOne.setExtradata("0");
            this.room.updateItem(this.teleportOne);
            user.getRoomUnit().removeStatus(RoomUnitStatus.MOVE);
            user.getRoomUnit().setCanWalk(true);
            user.getRoomUnit().isTeleporting = false;
            threading.run(new HopperActionFour(this.teleportOne, this.room, this.client), 500);
            return;
        }

        if (HopperGuard.userIn(this.client, this.room) != user) {
            // Left while the target room loaded.
            HopperGuard.abort(this.teleportOne, this.room);
            return;
        }

        if (targetRoom != this.room) {
            roomManager.leaveRoom(user, this.room, false);
            // Checked above, so the door's checks are not asked again; the user arrives on the hopper.
            roomManager.enterRoom(user, targetRoom.getId(), "", true, targetTile);
        }

        targetTeleport.setExtradata("2");
        targetRoom.updateItem(targetTeleport);
        // The target room's own tile: the room the user came from has another layout.
        user.getRoomUnit().setLocation(targetTile);
        user.getRoomUnit().setPreviousLocationZ(targetTeleport.getZ());
        user.getRoomUnit().setZ(targetTeleport.getZ());
        user.getRoomUnit().setRotation(RoomUserRotation.values()[targetTeleport.getRotation() % 8]);
        user.getRoomUnit().removeStatus(RoomUnitStatus.MOVE);
        targetRoom.sendComposer(new RoomUserStatusComposer(user.getRoomUnit()).compose());

        threading.run(new UserItemNewState(this.teleportOne, this.room, "0"), 500);
        threading.run(new HopperActionFour(targetTeleport, targetRoom, this.client), 500);

        if (targetTeleport instanceof InteractionCostumeHopper) {
            AchievementManager.progressAchievement(
                    user, environment.getAchievementManager().getAchievement("CostumeHopper"));
        }
    }
}
