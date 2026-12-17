package polaris.threading.runnables.hopper;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;

class HopperActionTwo implements Runnable {
    private static final Logger LOGGER = LoggerFactory.getLogger(HopperActionTwo.class);

    private final UserItem teleportOne;
    private final Room room;
    private final GameClient client;

    public HopperActionTwo(UserItem teleportOne, Room room, GameClient client) {
        this.teleportOne = teleportOne;
        this.room = room;
        this.client = client;
    }

    @Override
    public void run() {
        if (HopperGuard.userIn(this.client, this.room) == null || !HopperGuard.placed(this.teleportOne, this.room)) {
            HopperGuard.abort(this.teleportOne, this.room);
            return;
        }

        this.teleportOne.setExtradata("2");

        int targetRoomId = 0;
        int targetItemId = 0;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        // Only hoppers in open rooms: a locked, password or invisible room is no destination.
                        // base_item lives in items_hoppers: items has no such column, so every hopper failed.
                        "SELECT items.id, items.room_id FROM items_hoppers INNER JOIN items ON items_hoppers.item_id = items.id INNER JOIN rooms ON rooms.id = items.room_id WHERE items_hoppers.base_item = ? AND items.id != ? AND items.room_id > 0 AND rooms.state = 'open' ORDER BY RAND() LIMIT 1")) {
            statement.setInt(1, this.teleportOne.getBaseItem().getId());
            statement.setInt(2, this.teleportOne.getId());

            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    targetItemId = set.getInt("id");
                    targetRoomId = set.getInt("room_id");
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        if (targetRoomId != 0 && targetItemId != 0) {
            Emulator.getThreading()
                    .run(
                            new HopperActionThree(this.teleportOne, this.room, this.client, targetRoomId, targetItemId),
                            500);
        } else {
            this.teleportOne.setExtradata("0");
            this.client.getUser().getRoomUnit().setCanWalk(true);
            this.client.getUser().getRoomUnit().isTeleporting = false;
            Emulator.getThreading().run(new HopperActionFour(this.teleportOne, this.room, this.client), 500);
        }

        this.room.updateItem(this.teleportOne);
    }
}
