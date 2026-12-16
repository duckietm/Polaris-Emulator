package polaris.hotel.items.interactions;

import java.awt.Rectangle;
import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;

public class InteractionSnowboardSlope extends InteractionMultiHeight {
    public InteractionSnowboardSlope(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    public InteractionSnowboardSlope(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOn(roomUnit, room, objects);
        room.giveEffect(roomUnit, 97, -1);
    }

    @Override
    public void onWalkOff(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOff(roomUnit, room, objects);

        if (roomUnit.getEffectId() == 97) {
            room.giveEffect(roomUnit, 0, -1);
        }
    }

    @Override
    public void onPlace(Room room) {
        super.onPlace(room);

        Achievement snowboardBuild =
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("snowBoardBuild");

        AchievementManager.progressCountAchievement(
                room.getOwnerId(),
                snowboardBuild,
                room.getRoomSpecialTypes()
                        .getItemsOfType(InteractionSnowboardSlope.class)
                        .size());
    }

    @Override
    public void onPickUp(Room room) {
        for (User user : room.getUsersOnItem(this)) {
            if (user.getRoomUnit().getEffectId() == 97) {
                room.giveEffect(user, 0, -1);
            }
        }
    }

    @Override
    public void onMove(Room room, RoomTile oldLocation, RoomTile newLocation) {
        Rectangle newRect = RoomLayout.getRectangle(
                newLocation.x,
                newLocation.y,
                this.getBaseItem().getWidth(),
                this.getBaseItem().getLength(),
                this.getRotation());

        for (User user : room.getUsersOnItem(this)) {
            if (user.getRoomUnit().getEffectId() == 97
                    && !newRect.contains(
                            user.getRoomUnit().getCurrentLocation().x,
                            user.getRoomUnit().getCurrentLocation().y)) {
                room.giveEffect(user, 0, -1);
            }
        }
    }
}
