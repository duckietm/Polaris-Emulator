package polaris.hotel.items.interactions.games.tag.bunnyrun;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.games.tag.BunnyrunGame;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.games.tag.InteractionTagField;
import polaris.hotel.rooms.Room;

public class InteractionBunnyrunField extends InteractionTagField {
    public InteractionBunnyrunField(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem, BunnyrunGame.class);
    }

    public InteractionBunnyrunField(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells, BunnyrunGame.class);
    }

    @Override
    public void onPlace(Room room) {
        super.onPlace(room);

        // Counts the tiles in the room, as the snowboard slope does: picking one tile up and placing it
        // again no longer earns a level each time, and the room owner gets it, whoever placed the tile.
        Achievement achievement =
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("RbBunnyTag");

        if (achievement != null) {
            AchievementManager.progressCountAchievement(
                    room.getOwnerId(),
                    achievement,
                    room.getRoomSpecialTypes()
                            .getItemsOfType(InteractionBunnyrunField.class)
                            .size());
        }
    }
}
