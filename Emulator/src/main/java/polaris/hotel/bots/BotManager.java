package polaris.hotel.bots;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.generic.alerts.BotErrorComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertKeys;
import polaris.messages.outgoing.inventory.AddBotComposer;
import polaris.messages.outgoing.inventory.RemoveBotComposer;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;
import polaris.messages.outgoing.rooms.users.RoomUsersComposer;
import polaris.plugin.events.bots.BotPickUpEvent;
import polaris.plugin.events.bots.BotPlacedEvent;

public class BotManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(BotManager.class);

    private static final Map<String, Class<? extends Bot>> botDefenitions = new HashMap<>();
    public static volatile int MINIMUM_CHAT_SPEED = 7;
    public static volatile int MAXIMUM_CHAT_SPEED = 604800;
    public static volatile int MAXIMUM_CHAT_LENGTH = 120;
    public static volatile int MAXIMUM_NAME_LENGTH = 15;
    public static volatile int MAXIMUM_BOT_INVENTORY_SIZE = 25;

    public BotManager() throws Exception {
        long millis = System.currentTimeMillis();

        addBotDefinition("generic", Bot.class);
        addBotDefinition("bartender", ButlerBot.class);
        addBotDefinition("visitor_log", VisitorBot.class);
        addBotDefinition(FrankBot.BOT_TYPE, FrankBot.class);

        this.reload();

        LOGGER.info("Bot Manager -> Loaded! ({} MS)", System.currentTimeMillis() - millis);
    }

    public static void addBotDefinition(String type, Class<? extends Bot> botClazz) throws Exception {
        botClazz.getDeclaredConstructor(ResultSet.class).setAccessible(true);
        botDefenitions.put(type, botClazz);
    }

    public boolean reload() {
        for (Map.Entry<String, Class<? extends Bot>> set : botDefenitions.entrySet()) {
            try {
                Method m = set.getValue().getMethod("initialise");
                m.setAccessible(true);
                m.invoke(null);
            } catch (NoSuchMethodException _) {
                LOGGER.info(
                        "Bot Manager -> Failed to execute initialise method upon bot type '{}'. No Such Method!",
                        set.getKey());
                return false;
            } catch (Exception e) {
                LOGGER.info(
                        "Bot Manager -> Failed to execute initialise method upon bot type '{}'. Error: {}",
                        set.getKey(),
                        e.getMessage());
                return false;
            }
        }

        return true;
    }

    public Bot createBot(Map<String, String> data, String type) {
        return this.createBot(data, type, 0);
    }

    public Bot createBot(Map<String, String> data, String type, int ownerId) {
        if (ownerId <= 0) {
            LOGGER.error("Cannot create bot of type '{}' without a valid owner user id.", type);
            return null;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            return this.createBot(connection, data, type, ownerId);
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return null;
        }
    }

    public Bot createBot(Connection connection, Map<String, String> data, String type, int ownerId)
            throws SQLException {
        if (ownerId <= 0) return null;

        Bot bot = null;
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO bots (user_id, room_id, name, motto, figure, gender, type) VALUES (?, 0, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, ownerId);
            statement.setString(2, data.get("name"));
            statement.setString(3, data.get("motto"));
            statement.setString(4, data.get("figure"));
            statement.setString(5, data.get("gender").toUpperCase());
            statement.setString(6, type);
            statement.execute();
            try (ResultSet set = statement.getGeneratedKeys()) {
                if (set.next()) {
                    try (PreparedStatement stmt = connection.prepareStatement(
                            "SELECT users.username AS owner_name, bots.* FROM bots LEFT JOIN users ON bots.user_id = users.id WHERE bots.id = ? LIMIT 1")) {
                        stmt.setInt(1, set.getInt(1));
                        try (ResultSet resultSet = stmt.executeQuery()) {
                            if (resultSet.next()) {
                                bot = this.loadBot(resultSet);
                            }
                        }
                    }
                }
            }
        }

        return bot;
    }

    public void placeBot(Bot bot, User user, Room room, RoomTile location) {
        BotPlacedEvent event = new BotPlacedEvent(bot, location, user);
        Emulator.getPluginManager().fireEvent(event);

        if (event.isCancelled()) return;

        if (room != null && bot != null && user != null) {
            if (room.getOwnerId() == user.getUserInfo().getId()
                    || user.hasPermission(Permission.ACC_ANYROOMOWNER)
                    || user.hasPermission(Permission.ACC_PLACEFURNI)) {
                if (room.getCurrentBots().size() >= Room.MAXIMUM_BOTS
                        && !user.hasPermission(Permission.ACC_UNLIMITED_BOTS)) {
                    user.getClient().sendResponse(new BotErrorComposer(BotErrorComposer.ROOM_ERROR_MAX_BOTS));
                    return;
                }

                if (room.hasUsersAt(location.x, location.y)
                        || (!location.isWalkable()
                                && location.state != RoomTileState.SIT
                                && location.state != RoomTileState.LAY)) return;

                if (room.hasBotsAt(location.x, location.y)) {
                    user.getClient()
                            .sendResponse(
                                    new BotErrorComposer(BotErrorComposer.ROOM_ERROR_BOTS_SELECTED_TILE_NOT_FREE));
                    return;
                }

                RoomUnit roomUnit = new RoomUnit();
                // AIR: a placed bot faces direction 2.
                roomUnit.setRotation(RoomUserRotation.EAST);
                roomUnit.setLocation(location);

                double stackHeight = room.getTopHeightAt(location.x, location.y);
                roomUnit.setPreviousLocationZ(stackHeight);
                roomUnit.setZ(stackHeight);

                roomUnit.setPathFinderRoom(room);
                roomUnit.setRoomUnitType(RoomUnitType.BOT);
                roomUnit.setCanWalk(room.isAllowBotsWalk());
                bot.setRoomUnit(roomUnit);
                bot.setRoom(room);
                bot.onPlaceUpdate();
                room.addBot(bot);
                Emulator.getThreading().run(bot);
                room.sendComposer(new RoomUsersComposer(bot).compose());
                room.sendComposer(new RoomUserStatusComposer(bot.getRoomUnit()).compose());
                user.getInventory().getBotsComponent().removeBot(bot);
                user.getClient().sendResponse(new RemoveBotComposer(bot));
                bot.onPlace(user, room);

                UserItem topItem = room.getTopItemAt(location.x, location.y);

                if (topItem != null) {
                    try {
                        topItem.onWalkOn(bot.getRoomUnit(), room, null);
                    } catch (Exception e) {
                        LOGGER.error("Caught exception", e);
                    }
                }

                bot.cycle(false);
            } else {
                user.getClient()
                        .sendResponse(new BubbleAlertComposer(
                                BubbleAlertKeys.FURNITURE_PLACEMENT_ERROR.key,
                                FurnitureMovementError.NO_RIGHTS.errorCode));
            }
        }
    }

    public void pickUpBot(int botId, User user) {
        if (user.getUserInfo().getCurrentRoom() != null) {
            this.pickUpBot(user.getUserInfo().getCurrentRoom().getBot(Math.abs(botId)), user);
        }
    }

    public void pickUpBot(Bot bot, User user) {
        if (bot != null) {
            UserInfo receiverInfo = resolvePickupReceiver(bot, user);
            Room botRoom = bot.getRoom();
            if (receiverInfo == null || botRoom == null) {
                return;
            }

            BotPickUpEvent pickedUpEvent = new BotPickUpEvent(bot, user);
            Emulator.getPluginManager().fireEvent(pickedUpEvent);

            if (pickedUpEvent.isCancelled()) return;

            Room currentRoom = user != null ? user.getUserInfo().getCurrentRoom() : null;
            if (user == null
                    || bot.getOwnerId() == user.getUserInfo().getId()
                    || user.hasPermission(Permission.ACC_ANYROOMOWNER)
                    || (currentRoom != null
                            && (currentRoom.getOwnerId() == user.getUserInfo().getId()
                                    || user.hasPermission(Permission.ACC_PLACEFURNI)))) {
                // The bot goes back to its owner, who may not be the one picking it up (a room owner
                // or staff clearing a visitor's bot): handing it to the picker left two copies of the
                // same bot id, one in their inventory while the database named the visitor.
                User receiver = receiverInfo.getId()
                                == (user == null ? -1 : user.getUserInfo().getId())
                        ? user
                        : Emulator.getGameEnvironment().getUserManager().getUser(receiverInfo.getId());

                // The maximum is the picker's own: someone clearing another user's bot out of their room is
                // not stopped by how many bots they hold themselves. Reserving the place before the bot leaves
                // the room keeps two pickups at the same moment from both passing the check.
                boolean reserved =
                        receiver != null && receiver == user && !user.hasPermission(Permission.ACC_UNLIMITED_BOTS);
                if (reserved
                        && !user.getInventory()
                                .getBotsComponent()
                                .addBotWithin(bot, BotManager.MAXIMUM_BOT_INVENTORY_SIZE)) {
                    user.alert(Emulator.getTexts()
                            .getValue("error.bots.max.inventory")
                            .replace("%amount%", BotManager.MAXIMUM_BOT_INVENTORY_SIZE + ""));
                    return;
                }

                // Two pickups at the same moment both got past the checks: only the one that takes the bot out of
                // the room goes on, or the bot was handed over (and its thread started) twice. A place reserved
                // above is the same bot id, already put there by the pickup that won.
                if (!botRoom.removeBot(bot)) return;

                bot.onPickUp(user, botRoom);
                bot.stopFollowingUser();
                bot.setOwnerId(receiverInfo.getId());
                bot.setOwnerName(receiverInfo.getUsername());
                bot.needsUpdate(true);
                Emulator.getThreading().run(bot);

                if (receiver != null) {
                    if (!reserved) receiver.getInventory().getBotsComponent().addBot(bot);
                    receiver.getClient().sendResponse(new AddBotComposer(bot));
                }
            }
        }
    }

    private UserInfo resolvePickupReceiver(Bot bot, User picker) {
        if (picker != null && bot.getOwnerId() == picker.getUserInfo().getId()) {
            return picker.getUserInfo();
        }

        return Emulator.getGameEnvironment().getUserManager().getUserInfo(bot.getOwnerId());
    }

    public Bot loadBot(ResultSet set) {
        try {
            String type = set.getString("type");
            Class<? extends Bot> botClazz = botDefenitions.get(type);

            if (botClazz != null)
                return botClazz.getDeclaredConstructor(ResultSet.class).newInstance(set);
            else LOGGER.error("Unknown Bot Type: {}", type);
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }

        return null;
    }

    public boolean deleteBot(Bot bot) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement("DELETE FROM bots WHERE id = ? LIMIT 1")) {
            statement.setInt(1, bot.getId());
            return statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return false;
    }

    public void dispose() {
        for (Map.Entry<String, Class<? extends Bot>> set : botDefenitions.entrySet()) {
            try {
                Method m = set.getValue().getMethod("dispose");
                m.setAccessible(true);
                m.invoke(null);
            } catch (NoSuchMethodException _) {
                LOGGER.info(
                        "Bot Manager -> Failed to execute dispose method upon bot type '{}'. No Such Method!",
                        set.getKey());
            } catch (Exception e) {
                LOGGER.info(
                        "Bot Manager -> Failed to execute dispose method upon bot type '{}'. Error: {}",
                        set.getKey(),
                        e.getMessage());
            }
        }
    }
}
