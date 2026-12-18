package polaris.hotel.wiredofficial;

import polaris.hotel.items.FurnitureType;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;

/**
 * A camera target, spot or speaker as the cinematic operations name it: its category (10 floor furni, 20 wall furni,
 * 100 room unit), its id (the furni's wire id, a unit's room index) and its place in thousandths of a tile.
 */
public record WiredCinematicTarget(int category, int id, int x, int y, int z) {
    /** A furni: floor or wall, at its tile and height. */
    public static WiredCinematicTarget of(UserItem item) {
        boolean wall = item.getBaseItem() != null && item.getBaseItem().getType() == FurnitureType.WALL;
        return new WiredCinematicTarget(
                wall ? WiredCinematicOperation.CATEGORY_WALL : WiredCinematicOperation.CATEGORY_FLOOR,
                BuildersClubItemIds.toWire(item),
                item.getX() * 1000,
                item.getY() * 1000,
                thousandths(item.getZ()));
    }

    /** A user, pet or bot, at its tile and height. */
    public static WiredCinematicTarget of(RoomUnit unit) {
        return new WiredCinematicTarget(
                WiredCinematicOperation.CATEGORY_UNIT,
                unit.getId(),
                unit.getX() * 1000,
                unit.getY() * 1000,
                thousandths(unit.getZ()));
    }

    /** A speaker named only by category and id (a bubble to close). */
    public static WiredCinematicTarget speaker(int category, int id) {
        return new WiredCinematicTarget(category, id, 0, 0, 0);
    }

    /** Whether this names the same object as {@code category} and {@code id}. */
    public boolean is(int otherCategory, int otherId) {
        return this.category == otherCategory && this.id == otherId;
    }

    private static int thousandths(double value) {
        double scaled = Math.round(value * 1000.0);
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, scaled));
    }
}
