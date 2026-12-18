package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.bots.Bot;
import polaris.hotel.games.Game;
import polaris.hotel.games.GamePlayer;
import polaris.hotel.games.GameState;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wiredofficial.WiredExtraContextMenuItem;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.DefaultWiredServices;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredState;
import polaris.hotel.wired.core.WiredTextPlaceholderUtil;
import polaris.hotel.wiredofficial.WiredContextMenuItemData.Block;

/**
 * The official wired context menu: the rows the room's wf_xtra_context_menu_item add-ons show a viewer for a unit
 * (answer to WiredUserSelected 3122) or a furni (3571, answer to a furni click), and a click on a row (1390), which
 * fires the room's wf_trg_click_context_menu triggers for that button.
 *
 * <p>A row shows when its item has a button id, the clicked unit or furni passes the item's restrictions and every
 * active visibility predicate holds; it is enabled when every active enable predicate holds. Rows go by the add-on's
 * stack height, then its id. A viewer playing in a running game of the room gets no menus. The server checks
 * everything again on a click.
 */
public final class WiredContextMenus {
    /** At most this many rows go to the client. */
    public static final int MAX_ROWS = 50;
    /** A row's text after its placeholders is cut to this length. */
    public static final int MAX_ROW_TEXT = 256;

    /** The text of the custom event a click raises: prefix, menu type, ':', button id. */
    static final String EVENT_PREFIX = "context_menu:";

    private WiredContextMenus() {}

    /** The context menu items of the room, by stack height and then id. */
    public static List<WiredExtraContextMenuItem> items(Room room) {
        List<WiredExtraContextMenuItem> items = new ArrayList<>();
        if (room == null || room.getRoomSpecialTypes() == null) return items;
        for (InteractionWiredExtra extra : room.getRoomSpecialTypes().getExtras()) {
            if (extra instanceof WiredExtraContextMenuItem item) items.add(item);
        }
        items.sort(Comparator.comparingDouble(UserItem::getZ).thenComparingInt(UserItem::getId));
        return items;
    }

    /** Whether the room has an item with a button for this menu (user menu: true; furni menu: false). */
    public static boolean hasMenu(Room room, boolean userMenu) {
        for (WiredExtraContextMenuItem item : items(room)) {
            WiredContextMenuItemData data = item.data();
            if (data.isActive() && data.isUserMenu() == userMenu) return true;
        }
        return false;
    }

    /** The rows a viewer sees for a clicked unit (user, pet or bot). */
    public static List<WiredContextMenuRow> unitRows(Room room, User viewer, RoomUnit clicked) {
        return rows(room, viewer, clicked, null);
    }

    /** The rows a viewer sees for a clicked furni. */
    public static List<WiredContextMenuRow> furniRows(Room room, User viewer, UserItem furni) {
        return rows(room, viewer, null, furni);
    }

    private static List<WiredContextMenuRow> rows(Room room, User viewer, RoomUnit clicked, UserItem furni) {
        List<WiredContextMenuRow> rows = new ArrayList<>();
        if (room == null || viewer == null || viewer.getRoomUnit() == null || (clicked == null && furni == null)) {
            return rows;
        }
        if (inRunningGame(room, viewer)) return rows;
        for (WiredExtraContextMenuItem item : items(room)) {
            if (rows.size() >= MAX_ROWS) break;
            WiredContextMenuItemData data = item.data();
            if (!visible(room, viewer, clicked, furni, data)) continue;
            boolean enabled = enabled(room, viewer, clicked, furni, data);
            rows.add(new WiredContextMenuRow(
                    BuildersClubItemIds.toWire(item.getId()), text(room, viewer, clicked, furni, item), enabled));
        }
        return rows;
    }

    /** Whether the item shows for this viewer and target: active, right menu, restrictions and visibility. */
    static boolean visible(Room room, User viewer, RoomUnit clicked, UserItem furni, WiredContextMenuItemData data) {
        if (!data.isActive()) return false;
        if (data.isUserMenu() != (clicked != null)) return false;
        boolean allowed = clicked != null ? allowsUnit(room, viewer, clicked, data) : allowsFurni(furni, data);
        return allowed && all(room, viewer, clicked, furni, data, Block.VISIBILITY);
    }

    /** Whether the item's row may be clicked: every active enable predicate holds. */
    static boolean enabled(Room room, User viewer, RoomUnit clicked, UserItem furni, WiredContextMenuItemData data) {
        return all(room, viewer, clicked, furni, data, Block.ENABLED);
    }

    private static boolean all(
            Room room, User viewer, RoomUnit clicked, UserItem furni, WiredContextMenuItemData data, Block block) {
        WiredContextMenuVariables.Holders holders =
                new WiredContextMenuVariables.Holders(room, viewer.getRoomUnit(), clicked, furni);
        for (int i = 0; i < WiredContextMenuItemData.MAX_PREDICATES; i++) {
            if (!WiredContextMenuVariables.holds(data.predicate(block, i), holders)) return false;
        }
        return true;
    }

    /** The furni restrictions: floor and wall furni. */
    static boolean allowsFurni(UserItem furni, WiredContextMenuItemData data) {
        if (furni == null || furni.getBaseItem() == null) return false;
        return furni.getBaseItem().getType() == FurnitureType.WALL ? data.wall() : data.floor();
    }

    /** The unit restrictions: players (with the player scope), pets (with the pet scope) and bots. */
    static boolean allowsUnit(Room room, User viewer, RoomUnit clicked, WiredContextMenuItemData data) {
        RoomUnitType type = clicked.getRoomUnitType();
        if (type == RoomUnitType.USER) {
            if (!data.players()) return false;
            User target = room.getUser(clicked);
            return target != null && playerScope(viewer, target, data.playerScope());
        }
        if (type == RoomUnitType.PET) {
            if (!data.pets()) return false;
            Pet pet = room.getPet(clicked);
            if (pet == null) return false;
            boolean mine = pet.getUserId() == viewer.getUserInfo().getId();
            return switch (data.petScope()) {
                case WiredContextMenuItemData.PET_MINE -> mine;
                case WiredContextMenuItemData.PET_NOT_MINE -> !mine;
                default -> true;
            };
        }
        if (type == RoomUnitType.BOT) {
            return data.bots() && room.getBot(clicked) != null;
        }
        return false;
    }

    /** AIR's player scopes: 0 everyone, 1 same team, 4 other teams, 2 everyone but me, 3 only me. */
    static boolean playerScope(User viewer, User target, int scope) {
        boolean me = viewer.getUserInfo().getId() == target.getUserInfo().getId();
        return switch (scope) {
            case WiredContextMenuItemData.SCOPE_SAME_TEAM -> {
                GameTeamColors team = team(viewer);
                yield team != GameTeamColors.NONE && team == team(target);
            }
            case WiredContextMenuItemData.SCOPE_OTHER_TEAMS -> {
                GameTeamColors team = team(target);
                yield team != GameTeamColors.NONE && team != team(viewer);
            }
            case WiredContextMenuItemData.SCOPE_EXCEPT_ME -> !me;
            case WiredContextMenuItemData.SCOPE_ONLY_ME -> me;
            default -> true;
        };
    }

    private static GameTeamColors team(User user) {
        GamePlayer player = user.getUserInfo() != null ? user.getUserInfo().getGamePlayer() : null;
        GameTeamColors team = player != null ? player.getTeamColor() : null;
        return team != null ? team : GameTeamColors.NONE;
    }

    /** Whether the viewer plays in a running game of the room (AIR shows no wired menus in game mode). */
    static boolean inRunningGame(Room room, User viewer) {
        if (viewer.getUserInfo() == null || viewer.getUserInfo().getGamePlayer() == null) return false;
        if (room.getGames() == null) return false;
        for (Game game : room.getGames()) {
            if (game != null && game.getState() == GameState.RUNNING) return true;
        }
        return false;
    }

    /**
     * The row's text with its placeholders, as the show message action fills them: {@code %user%} (the viewer),
     * {@code %online_count%}, {@code %room_count%}, then the placeholder add-ons on the item's stack and the room's
     * global placeholders.
     */
    static String text(Room room, User viewer, RoomUnit clicked, UserItem furni, WiredExtraContextMenuItem item) {
        String text = item.data().buttonText();
        if (text.indexOf('%') >= 0) {
            String name = viewer.getUserInfo() != null ? viewer.getUserInfo().getUsername() : "";
            text = text.replace("%user%", name == null ? "" : name);
            GameEnvironment environment = WiredPlatform.gameEnvironment();
            if (environment != null && environment.getUserManager() != null) {
                text = text.replace(
                        "%online_count%",
                        Integer.toString(environment.getUserManager().getOnlineCount()));
            }
            if (environment != null && environment.getRoomManager() != null) {
                text = text.replace(
                        "%room_count%",
                        Integer.toString(
                                environment.getRoomManager().getActiveRooms().size()));
            }
        }
        if (text.contains("$(")) {
            WiredEvent event = WiredEvent.builder(WiredEvent.Type.CUSTOM, room)
                    .actor(viewer.getRoomUnit())
                    .targetUnit(clicked)
                    .sourceItem(furni)
                    .build();
            WiredContext ctx = new WiredContext(event, item, DefaultWiredServices.getInstance(), new WiredState(100));
            String resolved = WiredTextPlaceholderUtil.applyUsernamePlaceholders(ctx, text);
            text = resolved != null ? resolved : text;
        }
        return text.length() > MAX_ROW_TEXT ? text.substring(0, MAX_ROW_TEXT) : text;
    }

    /**
     * A click on a row (1390): the item must be in the room and still show, enabled, for this viewer and target; then
     * the room's click context menu triggers for its button fire, with the viewer as the triggering user, the clicked
     * unit as the clicked user (source 11) and the clicked furni as the triggering furni.
     *
     * @return whether the triggers were raised
     */
    public static boolean click(Room room, User viewer, boolean isUnit, int target, int itemId) {
        if (room == null || viewer == null || viewer.getRoomUnit() == null || itemId == 0) return false;
        if (room.getRoomSpecialTypes() == null) return false;
        InteractionWiredExtra extra = room.getRoomSpecialTypes().getExtra(BuildersClubItemIds.fromWire(room, itemId));
        if (!(extra instanceof WiredExtraContextMenuItem item)) return false;
        RoomUnit clicked = isUnit ? unitByIndex(room, target) : null;
        UserItem furni = isUnit ? null : furniByWireId(room, target);
        if (clicked == null && furni == null) return false;
        if (inRunningGame(room, viewer)) return false;
        WiredContextMenuItemData data = item.data();
        if (!visible(room, viewer, clicked, furni, data) || !enabled(room, viewer, clicked, furni, data)) return false;
        WiredManager.handleEvent(WiredEvent.builder(WiredEvent.Type.CUSTOM, room)
                .actor(viewer.getRoomUnit())
                .targetUnit(clicked)
                .sourceItem(furni)
                .text(eventText(data.menuType(), data.buttonId()))
                .build());
        return true;
    }

    /** The text of the custom event of a click on a button. */
    public static String eventText(int menuType, String buttonId) {
        return EVENT_PREFIX + menuType + ":" + buttonId;
    }

    /** Whether {@code event} is a click on a user-menu row: its target unit is then the clicked user (source 11). */
    public static boolean isUnitClickEvent(WiredEvent event) {
        return event != null
                && event.getType() == WiredEvent.Type.CUSTOM
                && event.getText()
                        .map(text -> text.startsWith(EVENT_PREFIX + WiredContextMenuItemData.MENU_USER + ":"))
                        .orElse(false);
    }

    /** The unit (user, bot or pet) a room index names, or null. */
    public static RoomUnit unitByIndex(Room room, int index) {
        if (room == null) return null;
        User user = room.getUserByRoomUnitId(index);
        if (user != null && user.getRoomUnit() != null) return user.getRoomUnit();
        Bot bot = room.getBotByRoomUnitId(index);
        if (bot != null && bot.getRoomUnit() != null) return bot.getRoomUnit();
        if (room.getCurrentPets() != null) {
            for (Pet pet : room.getCurrentPets().values()) {
                if (pet != null
                        && pet.getRoomUnit() != null
                        && pet.getRoomUnit().getId() == index) {
                    return pet.getRoomUnit();
                }
            }
        }
        return null;
    }

    /** The furni a client id names: positive a floor furni, negative a wall item (AIR's convention). */
    public static UserItem furniByWireId(Room room, int wireId) {
        if (room == null || wireId == 0 || wireId == Integer.MIN_VALUE) return null;
        boolean wall = wireId < 0;
        int itemId = BuildersClubItemIds.fromWire(room, wall ? -wireId : wireId);
        UserItem item = itemId > 0 ? room.getUserItem(itemId) : null;
        if (item == null || item.getBaseItem() == null) return null;
        return (item.getBaseItem().getType() == FurnitureType.WALL) == wall ? item : null;
    }

    /** The id the client knows a furni by in a furni menu: positive floor, negative wall. */
    public static int wireIdOf(UserItem furni) {
        int id = BuildersClubItemIds.toWire(furni);
        return furni.getBaseItem() != null && furni.getBaseItem().getType() == FurnitureType.WALL ? -id : id;
    }

    /**
     * The furni menu answer to a furni click: the rows, or null when the room has no furni menu for that kind of furni
     * or no row shows.
     */
    public static List<WiredContextMenuRow> furniClickRows(Room room, User viewer, UserItem furni) {
        if (room == null || furni == null || !hasMenu(room, false)) return null;
        List<WiredContextMenuRow> rows = furniRows(room, viewer, furni);
        return rows.isEmpty() ? null : rows;
    }

    /** The buttons the trigger editor offers (context entry 11): every item with a button, by item id. */
    public static List<WiredExtraContextMenuItem> buttons(Room room) {
        List<WiredExtraContextMenuItem> buttons = new ArrayList<>();
        for (WiredExtraContextMenuItem item : items(room)) {
            if (item.data().isActive()) buttons.add(item);
        }
        buttons.sort(Comparator.comparingInt(UserItem::getId));
        return buttons;
    }

    /** Whether the room has an item with this button for this menu (the trigger's invalid_item). */
    public static boolean hasButton(Room room, int menuType, String buttonId) {
        if (buttonId == null || buttonId.isEmpty()) return false;
        for (WiredExtraContextMenuItem item : items(room)) {
            WiredContextMenuItemData data = item.data();
            if (data.isActive()
                    && data.menuType() == menuType
                    && data.buttonId().equals(buttonId)) return true;
        }
        return false;
    }

    /**
     * The refusal of an add-on save, null when it may be saved: the shape checks, then another item of the room with
     * the same button for the same menu (duplicate_id), then each active predicate (invalid_predicate).
     */
    public static String saveRefusal(Room room, int itemId, WiredContextMenuItemData data) {
        String refusal = data.shapeRefusal();
        if (refusal != null) return refusal;
        if (data.isActive()) {
            for (WiredExtraContextMenuItem other : items(room)) {
                if (other.getId() == itemId) continue;
                WiredContextMenuItemData stored = other.data();
                if (stored.isActive()
                        && stored.menuType() == data.menuType()
                        && stored.buttonId().equals(data.buttonId())) {
                    return WiredContextMenuItemData.DUPLICATE_ID;
                }
            }
        }
        for (Block block : Block.values()) {
            for (int i = 0; i < WiredContextMenuItemData.MAX_PREDICATES; i++) {
                if (!WiredContextMenuVariables.saveable(room, data.menuType(), data.predicate(block, i))) {
                    return WiredContextMenuItemData.INVALID_PREDICATE;
                }
            }
        }
        return null;
    }
}
