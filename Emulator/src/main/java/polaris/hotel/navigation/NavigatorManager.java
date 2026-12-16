package polaris.hotel.navigation;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

public class NavigatorManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(NavigatorManager.class);

    public static volatile int MAXIMUM_RESULTS_PER_PAGE = 10;
    public static volatile boolean CATEGORY_SORT_USING_ORDER_NUM = false;

    public final Map<Integer, NavigatorPublicCategory> publicCategories = new HashMap<>();
    public final ConcurrentHashMap<String, NavigatorFilterField> filterSettings = new ConcurrentHashMap<>();
    public final Map<String, NavigatorFilter> filters = new HashMap<>();

    private static final String LIFTED_ROOMS_QUERY =
            "SELECT l.room_id, l.area_id, l.image, l.caption, r.name AS room_name"
                    + " FROM navigator_lifted_rooms l INNER JOIN rooms r ON r.id = l.room_id"
                    + " WHERE l.visible = '1' ORDER BY l.order_num ASC, l.id ASC";

    private volatile List<NavigatorLiftedRoom> liftedRooms = List.of();

    public NavigatorManager() {
        long millis = System.currentTimeMillis();

        this.filters.put(NavigatorPublicFilter.name, new NavigatorPublicFilter());
        this.filters.put(NavigatorHotelFilter.name, new NavigatorHotelFilter());
        this.filters.put(NavigatorRoomAdsFilter.name, new NavigatorRoomAdsFilter());
        this.filters.put(NavigatorUserFilter.name, new NavigatorUserFilter());
        this.filters.put(NavigatorFavoriteFilter.name, new NavigatorFavoriteFilter());

        LOGGER.info("Navigator Manager -> Loaded! ({} MS)", System.currentTimeMillis() - millis);
    }

    /**
     * Loads the public categories and the filters into new maps and publishes them in one short step. They used to be
     * cleared first and filled while the navigator read them; a staff pick category that did not exist (or was
     * hidden) threw and left the navigator half loaded; and a filter deleted from navigator_filter stayed active.
     */
    public void loadNavigator() {
        Map<Integer, NavigatorPublicCategory> categories = new HashMap<>();
        Map<String, NavigatorFilterField> fields = new HashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement();
                    ResultSet set = statement.executeQuery(
                            "SELECT * FROM navigator_publiccats WHERE visible = '1' ORDER BY order_num DESC")) {
                while (set.next()) {
                    categories.put(set.getInt("id"), new NavigatorPublicCategory(set));
                }
            }

            try (Statement statement = connection.createStatement();
                    ResultSet set = statement.executeQuery("SELECT * FROM navigator_publics WHERE visible = '1'")) {
                while (set.next()) {
                    NavigatorPublicCategory category = categories.get(set.getInt("public_cat_id"));

                    if (category != null) {
                        Room room =
                                Emulator.getGameEnvironment().getRoomManager().loadRoom(set.getInt("room_id"));

                        if (room != null) {
                            category.addRoom(room);
                        } else {
                            LOGGER.error(
                                    "Public room (ID: {} defined in navigator_publics does not exist!",
                                    set.getInt("room_id"));
                        }
                    }
                }
            }

            try (Statement statement = connection.createStatement();
                    ResultSet set = statement.executeQuery("SELECT * FROM navigator_filter")) {
                while (set.next()) {
                    NavigatorFilterField field = filterField(set);
                    if (field != null) fields.put(set.getString("key"), field);
                }
            }

            this.loadLiftedRooms(connection);
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return;
        }

        int staffPickCategoryId = Emulator.getConfig().getInt("hotel.navigator.staffpicks.categoryid");
        NavigatorPublicCategory staffPicks = categories.get(staffPickCategoryId);
        if (staffPicks != null) {
            for (Room room : Emulator.getGameEnvironment().getRoomManager().getRoomsStaffPromoted()) {
                staffPicks.addRoom(room);
            }
        } else {
            LOGGER.warn(
                    "hotel.navigator.staffpicks.categoryid {} is not a visible public category", staffPickCategoryId);
        }

        synchronized (this.publicCategories) {
            this.publicCategories.clear();
            this.publicCategories.putAll(categories);
        }
        this.filterSettings.putAll(fields);
        this.filterSettings.keySet().retainAll(fields.keySet());
    }

    /** The room method a navigator_filter row points at, or null when the row names none. */
    private static NavigatorFilterField filterField(ResultSet set) throws SQLException {
        Method field = null;
        Class<?> clazz = Room.class;

        if (set.getString("field").contains(".")) {
            for (String s : (set.getString("field")).split("\\.")) {
                try {
                    field = clazz.getDeclaredMethod(s);
                    clazz = field.getReturnType();
                } catch (Exception e) {
                    LOGGER.error("Caught exception", e);
                    break;
                }
            }
        } else {
            try {
                field = clazz.getDeclaredMethod(set.getString("field"));
            } catch (Exception e) {
                LOGGER.error("Caught exception", e);
                return null;
            }
        }

        if (field == null) return null;

        return new NavigatorFilterField(
                set.getString("key"),
                field,
                set.getString("database_query"),
                NavigatorFilterComparator.valueOf(set.getString("compare").toUpperCase()));
    }

    /** The rooms of the navigator's lifted list (AIR NavigatorLifted), in display order. */
    public List<NavigatorLiftedRoom> getLiftedRooms() {
        return this.liftedRooms;
    }

    private void loadLiftedRooms(Connection connection) {
        try (Statement statement = connection.createStatement();
                ResultSet set = statement.executeQuery(LIFTED_ROOMS_QUERY)) {
            this.liftedRooms = readLiftedRooms(set);
        } catch (SQLException e) {
            LOGGER.error("Could not load navigator_lifted_rooms", e);
        }
    }

    /** Reads lifted rooms from a result set; an empty caption falls back to the room's name. */
    static List<NavigatorLiftedRoom> readLiftedRooms(ResultSet set) throws SQLException {
        List<NavigatorLiftedRoom> rooms = new ArrayList<>();
        while (set.next()) {
            String caption = set.getString("caption");
            if (caption == null || caption.isBlank()) caption = set.getString("room_name");
            rooms.add(new NavigatorLiftedRoom(
                    set.getInt("room_id"), set.getInt("area_id"), set.getString("image"), caption));
        }
        return List.copyOf(rooms);
    }

    public NavigatorFilterComparator comperatorForField(Method field) {
        for (Map.Entry<String, NavigatorFilterField> set : this.filterSettings.entrySet()) {
            if (set.getValue().field == field) {
                return set.getValue().comparator;
            }
        }

        return null;
    }

    public List<Room> getRoomsForCategory(String category, User user) {
        List<Room> rooms = new ArrayList<>();

        switch (category) {
            case "my":
                rooms = Emulator.getGameEnvironment().getRoomManager().getRoomsForUser(user);
                break;
            case "favorites":
                rooms = Emulator.getGameEnvironment().getRoomManager().getRoomsFavourite(user);
                break;
            case "history_freq":
                rooms = Emulator.getGameEnvironment().getRoomManager().getRoomsVisited(user, false, 10);
                break;
            case "my_groups":
                rooms = Emulator.getGameEnvironment().getRoomManager().getGroupRooms(user, 25);
                break;
            case "with_rights":
                rooms = Emulator.getGameEnvironment().getRoomManager().getRoomsWithRights(user);
                break;
            case "official-root":
                rooms = Emulator.getGameEnvironment().getRoomManager().getPublicRooms();
                break;
            case "popular":
                rooms = Emulator.getGameEnvironment()
                        .getRoomManager()
                        .getPopularRooms(user, Emulator.getConfig().getInt("hotel.navigator.popular.amount"));
                break;
            case "categories":
                rooms = Emulator.getGameEnvironment().getRoomManager().getRoomsPromoted();
                break;
            case "with_friends":
                rooms = Emulator.getGameEnvironment().getRoomManager().getRoomsWithFriendsIn(user, 25);
                break;
            case "highest_score":
                rooms = Emulator.getGameEnvironment().getRoomManager().getTopRatedRooms(25);
                break;
            default:
                return null;
        }

        Collections.sort(rooms);

        return rooms;
    }
}
