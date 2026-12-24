package polaris.messages.incoming.navigator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import polaris.Emulator;
import polaris.hotel.navigation.DisplayMode;
import polaris.hotel.navigation.DisplayOrder;
import polaris.hotel.navigation.ListMode;
import polaris.hotel.navigation.NavigatorFilter;
import polaris.hotel.navigation.NavigatorHotelFilter;
import polaris.hotel.navigation.NavigatorManager;
import polaris.hotel.navigation.NavigatorTextSearch;
import polaris.hotel.navigation.SearchAction;
import polaris.hotel.navigation.SearchResultList;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomCategory;
import polaris.hotel.rooms.RoomManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.navigator.NewNavigatorSearchResultsComposer;

public class RequestNewNavigatorRoomsEvent extends MessageHandler {
    private static final int MAX_VIEW_LENGTH = 128;
    private static final int MAX_QUERY_LENGTH = 64;

    @Override
    public int getRatelimit() {
        return 200;
    }

    @Override
    public void handle() throws Exception {
        String view = this.packet.readString();
        String query = this.packet.readString();
        if (view.length() > MAX_VIEW_LENGTH) return;
        if (query.length() > MAX_QUERY_LENGTH) query = query.substring(0, MAX_QUERY_LENGTH);
        // "Show more" under a text search asks for the block named "query" with the same text.
        boolean expanded = view.equals("query");
        if (view.equals("query")) view = "hotel_view";
        if (view.equals("groups")) view = "hotel_view";

        RoomManager roomManager = Emulator.getGameEnvironment().getRoomManager();
        NavigatorFilter filter =
                Emulator.getGameEnvironment().getNavigatorManager().filters.get(view);
        RoomCategory category = this.shownCategory(roomManager, view);

        if (filter == null) {
            List<Room> rooms = Emulator.getGameEnvironment()
                    .getNavigatorManager()
                    .getRoomsForCategory(view, this.client.getUser());

            // An opened list ("my rooms", "popular", ...) with a text: the rooms of that list the text finds.
            if (rooms != null && !query.isEmpty()) {
                this.client.sendResponse(
                        new NewNavigatorSearchResultsComposer(view, query, this.searchRooms(rooms, query)));
                return;
            }

            if (rooms != null) {
                List<SearchResultList> resultLists = new ArrayList<>();
                resultLists.add(new SearchResultList(
                        0,
                        view,
                        query,
                        SearchAction.NONE,
                        this.client
                                .getUser()
                                .getUserStats()
                                .navigatorWindowSettings
                                .getListModeForCategory(view, ListMode.LIST),
                        this.client
                                .getUser()
                                .getUserStats()
                                .navigatorWindowSettings
                                .getDisplayModeForCategory(view, DisplayMode.VISIBLE),
                        rooms,
                        true,
                        true,
                        DisplayOrder.ACTIVITY,
                        -1));
                this.client.sendResponse(new NewNavigatorSearchResultsComposer(view, query, resultLists));
                return;
            }
        }

        if (query.isEmpty()) {
            if (filter == null) {
                if (category == null) return;

                this.client.sendResponse(new NewNavigatorSearchResultsComposer(
                        view, query, this.openedCategory(roomManager, category, view)));
                return;
            }

            List<SearchResultList> resultLists = filter.getResult(this.client.getUser());
            Collections.sort(resultLists);
            this.client.sendResponse(new NewNavigatorSearchResultsComposer(view, query, resultLists));
            return;
        }

        // A text typed in the hotel tab (or in one of its categories) searches every room; in another tab it
        // searches the rooms of that tab, by the same rules.
        if (filter == null || filter instanceof NavigatorHotelFilter) {
            this.client.sendResponse(new NewNavigatorSearchResultsComposer(
                    view,
                    query,
                    this.searchText(roomManager, query, expanded, category != null ? category.getId() : -1)));
            return;
        }

        this.client.sendResponse(new NewNavigatorSearchResultsComposer(
                view, query, this.searchTab(filter.getResult(this.client.getUser()), query)));
    }

    /**
     * The rooms of a tab's own lists that a search text finds, as the one block named "query": the rooms of the owner
     * the text names first, then the busiest. A tab holds few rooms, so there is no "show more" here (it would leave
     * the tab); at most {@link NavigatorTextSearch#EXPANDED_LIMIT} rooms are listed.
     */
    private List<SearchResultList> searchTab(List<SearchResultList> tabLists, String query) {
        List<Room> candidates = new ArrayList<>();

        for (SearchResultList tabList : tabLists) {
            candidates.addAll(tabList.rooms);
        }

        return this.searchRooms(candidates, query);
    }

    /** The rooms among the given ones that a search text finds, as the one block named "query". */
    private List<SearchResultList> searchRooms(List<Room> candidates, String query) {
        NavigatorTextSearch.Query search = NavigatorTextSearch.parse(query);
        List<SearchResultList> resultLists = new ArrayList<>();
        Map<Integer, Room> found = new LinkedHashMap<>();
        Map<Integer, Boolean> ownerNamed = new HashMap<>();

        for (Room room : candidates) {
            if (found.containsKey(room.getId())) continue;

            NavigatorTextSearch.RoomText text = new NavigatorTextSearch.RoomText(
                    room.getOwnerName(),
                    room.getName(),
                    room.getTags(),
                    room.belongsToGuild() ? room.getGuildName() : "",
                    room.getDescription(),
                    room.isPromoted()
                            ? room.getPromotion().getTitle() + " "
                                    + room.getPromotion().getDescription()
                            : "");

            if (!NavigatorTextSearch.matches(search, text)) continue;

            found.put(room.getId(), room);
            ownerNamed.put(room.getId(), NavigatorTextSearch.isOwner(search, text));
        }

        if (found.isEmpty()) return resultLists;

        List<Room> rooms = new ArrayList<>(found.values());
        rooms.sort(Comparator.comparing((Room room) -> !ownerNamed.get(room.getId()))
                .thenComparing(Room::getUserCount, Comparator.reverseOrder())
                .thenComparing(Room::getId));

        resultLists.add(new SearchResultList(
                0,
                "query",
                "",
                SearchAction.NONE,
                ListMode.LIST,
                DisplayMode.VISIBLE,
                new ArrayList<>(rooms.subList(0, Math.min(NavigatorTextSearch.EXPANDED_LIMIT, rooms.size()))),
                true,
                true,
                DisplayOrder.GIVEN,
                -1));
        return resultLists;
    }

    /**
     * The rooms a search text finds, as the one block named "query": the configured number of rooms with "show more"
     * when there are more, or up to {@link NavigatorTextSearch#EXPANDED_LIMIT} with "back" once more was asked for.
     * No rooms, no block: the navigator then says nothing was found.
     */
    private List<SearchResultList> searchText(RoomManager roomManager, String query, boolean expanded, int categoryId) {
        NavigatorTextSearch.Query search = NavigatorTextSearch.parse(query);
        List<SearchResultList> resultLists = new ArrayList<>();

        if (search.isBlank()) return resultLists;

        boolean showInvisible = this.client.getUser().hasPermission(Permission.ACC_ENTERANYROOM)
                || this.client.getUser().hasPermission(Permission.ACC_ANYROOMOWNER);
        int shown = expanded
                ? NavigatorTextSearch.EXPANDED_LIMIT
                : Math.clamp(NavigatorManager.MAXIMUM_RESULTS_PER_PAGE, 1, NavigatorTextSearch.EXPANDED_LIMIT);
        List<Room> found =
                roomManager.searchRooms(NavigatorTextSearch.statement(search, showInvisible, categoryId, shown + 1));

        if (found.isEmpty()) return resultLists;

        SearchAction action =
                expanded ? SearchAction.BACK : found.size() > shown ? SearchAction.MORE : SearchAction.NONE;

        resultLists.add(new SearchResultList(
                0,
                "query",
                "",
                action,
                ListMode.LIST,
                DisplayMode.VISIBLE,
                new ArrayList<>(found.subList(0, Math.min(shown, found.size()))),
                true,
                showInvisible,
                DisplayOrder.GIVEN,
                -1));
        return resultLists;
    }

    /**
     * The category a "show more" names, by its stored name or by the caption the hotel tab lists it under; null when
     * there is none or the player's rank does not see it.
     */
    private RoomCategory shownCategory(RoomManager roomManager, String code) {
        for (RoomCategory category : roomManager.getRoomCategories().values()) {
            if (!namesCategory(category, code)) continue;
            if (roomManager.hasCategory(category.getId(), this.client.getUser())) return category;
        }

        return null;
    }

    static boolean namesCategory(RoomCategory category, String code) {
        return !code.isEmpty()
                && (code.equalsIgnoreCase(category.getCaptionSave()) || code.equalsIgnoreCase(category.getCaption()));
    }

    /** Every room of one category, as the block "show more" opens: with "back" in place of "show more". */
    private List<SearchResultList> openedCategory(RoomManager roomManager, RoomCategory category, String code) {
        List<Room> rooms = roomManager.getActiveRooms(category.getId());
        rooms.removeIf(Room::isPublicRoom);
        List<SearchResultList> resultLists = new ArrayList<>();

        if (rooms.isEmpty()) return resultLists;

        boolean showInvisible = this.client.getUser().hasPermission(Permission.ACC_ENTERANYROOM)
                || this.client.getUser().hasPermission(Permission.ACC_ANYROOMOWNER);

        resultLists.add(new SearchResultList(
                0,
                code,
                category.getCaption(),
                SearchAction.BACK,
                this.client
                        .getUser()
                        .getUserStats()
                        .navigatorWindowSettings
                        .getListModeForCategory(category.getCaptionSave()),
                DisplayMode.VISIBLE,
                rooms,
                true,
                showInvisible,
                DisplayOrder.ORDER_NUM,
                category.getOrder()));
        return resultLists;
    }
}
