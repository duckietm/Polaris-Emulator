package polaris.hotel.rooms;

/** Who stands where in a room. */
public final class RoomOccupancy {

    private RoomOccupancy() {}

    /** Whether a player, pet or bot stands on the tile. */
    public static boolean hasUnitsAt(Room room, int x, int y) {
        return room.hasUsersAt(x, y) || room.hasPetsAt(x, y) || room.hasBotsAt(x, y);
    }
}
