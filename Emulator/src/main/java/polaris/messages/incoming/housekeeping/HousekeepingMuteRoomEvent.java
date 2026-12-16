package polaris.messages.incoming.housekeeping;

import java.util.function.Predicate;
import polaris.Emulator;
import polaris.hotel.rooms.Room;

/**
 * Room-wide mute from housekeeping (and RCON): minutes == 0 unmutes, minutes &gt; 0 mutes the room for that long.
 * The room cycle lifts the mute when the time is up; an operator can still unmute earlier. The mute is kept in
 * memory, as the owner's own mute is, so a room that unloads comes back unmuted.
 */
public class HousekeepingMuteRoomEvent extends HousekeepingHandler {
    @Override
    protected String requiredPermission() {
        return HousekeepingAreas.ROOMS;
    }

    public static final String ACTION_KEY = "room.mute";

    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        if (!this.allowed()) {
            return;
        }

        int roomId = this.packet.readInt();
        int minutes = this.packet.readInt();

        this.reply(
                ACTION_KEY,
                mute(
                        this.operator(),
                        roomId,
                        minutes,
                        room -> HousekeepingRoomGuard.canManageRoom(this.client.getUser(), room)));
    }

    /**
     * Mutes a room for {@code minutes} (&gt; 0) or unmutes it (0).
     *
     * @param mayManage the operator's rank guard on the room's owner
     */
    public static HousekeepingResult mute(
            HousekeepingOperator operator, int roomId, int minutes, Predicate<Room> mayManage) {
        if (roomId <= 0 || minutes < 0) {
            return HousekeepingResult.fail("housekeeping.error.invalid_input");
        }

        Room room = Emulator.getGameEnvironment().getRoomManager().loadRoom(roomId, false);

        if (room == null) {
            return HousekeepingResult.fail("housekeeping.error.room_not_found");
        }

        if (!mayManage.test(room)) {
            return HousekeepingResult.fail("housekeeping.error.rank_too_high");
        }

        if (minutes > 0) {
            room.muteUntil(System.currentTimeMillis() + minutes * 60_000L);
        } else {
            room.setMuted(false);
        }

        polaris.hotel.modtool.HousekeepingAuditLog.log(
                operator.id(),
                operator.name(),
                ACTION_KEY,
                polaris.hotel.modtool.HousekeepingAuditLog.TARGET_ROOM,
                roomId,
                room.getName(),
                "roomId=" + roomId + " minutes=" + minutes + " muted=" + (minutes > 0),
                operator.ip());
        return HousekeepingResult.ok(roomId);
    }
}
