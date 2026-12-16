package polaris.hotel.items.interactions.games.tag.rollerskate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import polaris.Emulator;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.games.tag.RollerskateGame;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.games.tag.InteractionTagField;
import polaris.hotel.items.interactions.games.tag.TagFieldTime;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;

public class InteractionRollerskateField extends InteractionTagField {
    /** Shared by every tile of this rink type, so the seconds carry over from tile to tile. */
    private static final TagFieldTime SKATE_TIME = new TagFieldTime();

    private final HashMap<User, Integer> stepTimes = new HashMap<>();

    public InteractionRollerskateField(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem, RollerskateGame.class);
    }

    public InteractionRollerskateField(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells, RollerskateGame.class);
    }

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOn(roomUnit, room, objects);

        User user = room.getUser(roomUnit);
        if (user != null) this.stepTimes.put(user, Emulator.getIntUnixTimestamp());
    }

    @Override
    public void onWalkOff(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOff(roomUnit, room, objects);

        User user = room.getUser(roomUnit);
        if (user != null && this.stepTimes.containsKey(user)) {
            int minutes = SKATE_TIME.addSeconds(
                    user.getUserInfo().getId(), Emulator.getIntUnixTimestamp() - this.stepTimes.remove(user));

            if (minutes > 0) {
                AchievementManager.progressAchievement(
                        user,
                        Emulator.getGameEnvironment().getAchievementManager().getAchievement("RbTagC"),
                        minutes);
            }
        }
    }

    @Override
    public void onPlace(Room room) {
        super.onPlace(room);

        // Counts the tiles in the room, as the snowboard slope does: picking one tile up and placing it
        // again no longer earns a level each time, and the room owner gets it, whoever placed the tile.
        Achievement achievement =
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("RbTagA");

        if (achievement != null) {
            AchievementManager.progressCountAchievement(
                    room.getOwnerId(),
                    achievement,
                    room.getRoomSpecialTypes()
                            .getItemsOfType(InteractionRollerskateField.class)
                            .size());
        }
    }
}
