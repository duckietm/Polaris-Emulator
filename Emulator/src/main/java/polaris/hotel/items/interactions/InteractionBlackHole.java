package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;

public class InteractionBlackHole extends InteractionGate {
    public InteractionBlackHole(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionBlackHole(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void onPlace(Room room) {
        Achievement holeCountAchievement =
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("RoomDecoHoleFurniCount");

        // The room's holes are counted, so the room owner earns them (as the snowboard slope does).
        AchievementManager.progressCountAchievement(
                room.getOwnerId(),
                holeCountAchievement,
                room.getRoomSpecialTypes()
                        .getItemsOfType(InteractionBlackHole.class)
                        .size());

        super.onPlace(room);
    }
}
