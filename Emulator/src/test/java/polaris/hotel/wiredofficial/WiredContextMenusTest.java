package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.games.GameState;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wiredofficial.WiredExtraContextMenuItem;
import polaris.hotel.items.interactions.wiredofficial.WiredTriggerClickContextMenu;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.DefaultWiredServices;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredState;
import polaris.hotel.wired.protocol.WiredVariableTargets;
import polaris.hotel.wiredofficial.ContextMenuRoom.Edit;
import polaris.hotel.wiredofficial.WiredContextMenuItemData.Block;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.wired.WiredEnvironmentComposer;

/** The room side of the wired context menu: save checks, rows, predicates, restrictions and clicks. */
class WiredContextMenusTest {
    private static final int GLOBAL = WiredVariableTargets.OFFICIAL_GLOBAL;
    private static final int USER = WiredVariableTargets.OFFICIAL_USER;
    private static final int FURNI = WiredVariableTargets.OFFICIAL_FURNI;

    private ContextMenuRoom world;
    private User viewer;
    private User other;
    private MockedStatic<WiredManager> manager;
    private final List<WiredEvent> raised = new ArrayList<>();

    @BeforeEach
    void setUp() {
        this.world = new ContextMenuRoom();
        this.viewer = this.world.user(1);
        this.other = this.world.user(2);
        this.manager = mockStatic(WiredManager.class);
        this.manager
                .when(() -> WiredManager.handleEvent(any(WiredEvent.class)))
                .thenAnswer(call -> this.raised.add(call.getArgument(0)));
    }

    @AfterEach
    void tearDown() {
        this.manager.close();
    }

    private static String refusal(WiredExtraContextMenuItem item, WiredSettings settings) {
        return assertThrows(WiredSaveRefusedException.class, () -> item.saveData(settings, null))
                .getMessage();
    }

    private String refusal(Edit edit) {
        return refusal(this.world.item(900, 0), edit.settings(this.world.room));
    }

    private List<WiredContextMenuRow> rowsFor(RoomUnit clicked) {
        return WiredContextMenus.unitRows(this.world.room, this.viewer, clicked);
    }

    private boolean shows(Edit edit, RoomUnit clicked) {
        this.world.extras.clear();
        this.world.item(50, 0, edit);
        return !this.rowsFor(clicked).isEmpty();
    }

    // ---------------------------------------------------------------- save

    @Test
    void aButtonIdIsUniqueInTheRoomPerMenuType() {
        this.world.item(10, 0, Edit.user("wave", "Wave"));
        assertEquals(WiredContextMenuItemData.DUPLICATE_ID, this.refusal(Edit.user("wave", "Wave again")));
        this.world.extras.removeIf(extra -> extra.getId() == 900);

        this.world.item(11, 0, Edit.furni("wave", "Furni wave")); // the furni menu has its own ids
        WiredExtraContextMenuItem first = (WiredExtraContextMenuItem) this.world.specialTypes.getExtra(10);
        first.saveData(Edit.user("wave", "Wave, edited").settings(this.world.room), null); // its own id again
        assertEquals("Wave, edited", first.data().buttonText());

        this.world.item(12, 0, Edit.user("", ""));
        this.world.item(13, 0, Edit.user("", "")); // inactive boxes never clash
    }

    @Test
    void aRefusedSaveKeepsTheStoredSettings() {
        WiredExtraContextMenuItem item = this.world.item(10, 0, Edit.user("wave", "Wave"));
        assertEquals(
                WiredContextMenuItemData.INVALID_ID,
                refusal(item, Edit.user("bad id", "x").settings(this.world.room)));
        assertEquals("wave", item.data().buttonId());
    }

    @Test
    void eachShapeErrorHasItsKey() {
        assertEquals(WiredContextMenuItemData.INVALID_ID, this.refusal(Edit.user("a b", "x")));
        assertEquals(WiredContextMenuItemData.INVALID_TEXT, this.refusal(Edit.user("a", "")));
        assertEquals(
                WiredContextMenuItemData.INVALID_RESTRICTIONS,
                this.refusal(Edit.user("a", "b").set(48, 9)));
    }

    @Test
    void aPredicateMustNameAReadableVariableOfATargetTheMenuOffers() {
        String invalid = WiredContextMenuItemData.INVALID_PREDICATE;
        this.world.global(500, 3);
        this.world.define(600, true, false);
        this.world.define(700, true, false);
        this.world.define(800, false, false); // no value
        this.world.define(801, true, true); // a pointer: only exists while a stack runs

        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 0, GLOBAL, "custom:999", 1, 0)));
        assertEquals(invalid, this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 0, GLOBAL, "", 1, 0)));
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b").predicate(Block.ENABLED, 2, 0, FURNI, "custom:700", 1, 0)),
                "a user menu has no clicked furni");
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 3, GLOBAL, "custom:500", 1, 0)));
        assertEquals(
                invalid, this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 0, -20, "custom:500", 1, 0)));
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 0, GLOBAL, "custom:801", 1, 0)));
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:800", 1, 0)),
                "a compare needs a value");
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 6, 0)));
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b")
                        .predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 1, 0)
                        .reference(Block.VISIBILITY, 0, GLOBAL, "custom:998")));
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b")
                        .predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 1, 0)
                        .reference(Block.VISIBILITY, 0, GLOBAL, "custom:800")),
                "the reference needs a value too");
        assertEquals(
                invalid,
                this.refusal(Edit.user("a", "b")
                        .predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 1, 0)
                        .set(5, 2)),
                "unknown reference kind");

        // Accepted: exists on a valueless variable, the furni target in a furni menu, a valued reference.
        this.world.item(20, 0, Edit.user("ok1", "b").predicate(Block.VISIBILITY, 0, 0, GLOBAL, "custom:800", 1, 0));
        this.world.item(21, 0, Edit.furni("ok2", "b").predicate(Block.ENABLED, 1, 1, FURNI, "custom:700", 1, 0));
        this.world.item(
                22,
                0,
                Edit.user("ok3", "b")
                        .predicate(Block.VISIBILITY, 2, 2, USER, "custom:600", 4, 0)
                        .reference(Block.VISIBILITY, 2, GLOBAL, "custom:500"));
        this.world.item(23, 0, Edit.user("ok4", "b").predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 0, 9));
    }

    // ---------------------------------------------------------------- predicates

    @Test
    void existsAndAbsentLookAtTheVariable() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.global(500, 3);
        assertTrue(
                this.shows(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 0, GLOBAL, "custom:500", 1, 0), clicked));
        assertFalse(
                this.shows(Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 1, GLOBAL, "custom:500", 1, 0), clicked));

        // The variable leaves the room after the save: absent now holds.
        this.world.globals.remove(500);
        assertFalse(this.rowsFor(clicked).isEmpty(), "absent holds once the variable is gone");
    }

    @Test
    void matchesComparesWithEveryOfficialComparator() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.global(500, 5);
        // comparator: expected result for value 5 against 4, 5, 6
        boolean[][] expected = {
            {false, false, true}, // 0 <
            {false, true, false}, // 1 =
            {true, false, false}, // 2 >
            {false, true, true}, // 3 <=
            {true, false, true}, // 4 !=
            {true, true, false}, // 5 >=
        };
        for (int comparator = 0; comparator < 6; comparator++) {
            for (int i = 0; i < 3; i++) {
                int constant = 4 + i;
                assertEquals(
                        expected[comparator][i],
                        this.shows(
                                Edit.user("a", "b")
                                        .predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", comparator, constant),
                                clicked),
                        "5 " + comparator + " " + constant);
            }
        }
    }

    @Test
    void matchesCanCompareWithAnotherVariable() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.global(500, 5);
        this.world.global(501, 5);
        Edit edit = Edit.user("a", "b")
                .predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 1, 99)
                .reference(Block.VISIBILITY, 0, GLOBAL, "custom:501");
        assertTrue(this.shows(edit, clicked));
        this.world.globals.put(501, 6);
        assertTrue(this.rowsFor(clicked).isEmpty());
        this.world.globals.remove(501);
        assertTrue(this.rowsFor(clicked).isEmpty(), "a reference that is gone never matches");
    }

    @Test
    void aUserVariableIsTheViewersOrTheClickedUnits() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.userValue(this.viewer, 600, 1);
        this.world.userValue(this.other, 600, 2);

        Edit viewers = Edit.user("a", "b").predicate(Block.VISIBILITY, 0, 2, USER, "custom:600", 1, 1);
        assertTrue(this.shows(viewers, clicked));

        Edit clickeds = Edit.user("a", "b")
                .predicate(Block.VISIBILITY, 0, 2, USER, "custom:600", 1, 2)
                .source(Block.VISIBILITY, 0, WiredSourceUtil.SOURCE_CLICKED_USER);
        assertTrue(this.shows(clickeds, clicked));
        assertFalse(this.shows(clickeds, this.viewer.getRoomUnit()), "clicking yourself reads your own value");

        Edit exists = Edit.user("a", "b")
                .predicate(Block.VISIBILITY, 0, 0, USER, "custom:600", 1, 0)
                .source(Block.VISIBILITY, 0, WiredSourceUtil.SOURCE_CLICKED_USER);
        assertFalse(this.shows(exists, this.world.bot(30)), "a bot without the variable");
    }

    @Test
    void aFurniVariableIsTheClickedFurnis() {
        UserItem chair = this.world.floor(300);
        UserItem lamp = this.world.floor(301);
        this.world.furniValue(chair, 700, 3);
        this.world.item(50, 0, Edit.furni("sit", "Sit").predicate(Block.VISIBILITY, 0, 0, FURNI, "custom:700", 1, 0));

        assertEquals(
                1,
                WiredContextMenus.furniRows(this.world.room, this.viewer, chair).size());
        assertTrue(
                WiredContextMenus.furniRows(this.world.room, this.viewer, lamp).isEmpty());
    }

    @Test
    void enablePredicatesGreyTheRowOut() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.global(500, 1);
        this.world.item(
                50,
                0,
                Edit.user("a", "b")
                        .predicate(Block.ENABLED, 0, 2, GLOBAL, "custom:500", 1, 1)
                        .predicate(Block.ENABLED, 2, 0, GLOBAL, "custom:500", 1, 0));
        assertTrue(this.rowsFor(clicked).getFirst().enabled());
        this.world.globals.put(500, 2);
        List<WiredContextMenuRow> rows = this.rowsFor(clicked);
        assertEquals(1, rows.size(), "still shown");
        assertFalse(rows.getFirst().enabled());
    }

    @Test
    void everyActiveVisibilityPredicateMustHold() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.global(500, 1);
        this.world.global(501, 2);
        Edit edit = Edit.user("a", "b")
                .predicate(Block.VISIBILITY, 0, 2, GLOBAL, "custom:500", 1, 1)
                .predicate(Block.VISIBILITY, 2, 2, GLOBAL, "custom:501", 1, 2);
        assertTrue(this.shows(edit, clicked));
        this.world.globals.put(501, 3);
        assertTrue(this.rowsFor(clicked).isEmpty());
    }

    // ---------------------------------------------------------------- restrictions

    @Test
    void playerScopes() {
        RoomUnit me = this.viewer.getRoomUnit();
        RoomUnit you = this.other.getRoomUnit();
        assertTrue(this.shows(Edit.user("a", "b"), you));
        assertTrue(this.shows(Edit.user("a", "b"), me));
        assertFalse(this.shows(Edit.user("a", "b").set(45, 0), you), "players off");

        assertTrue(this.shows(Edit.user("a", "b").set(48, 2), you));
        assertFalse(this.shows(Edit.user("a", "b").set(48, 2), me), "everyone but me");
        assertFalse(this.shows(Edit.user("a", "b").set(48, 3), you));
        assertTrue(this.shows(Edit.user("a", "b").set(48, 3), me), "only me");

        assertFalse(this.shows(Edit.user("a", "b").set(48, 1), you), "no teams: nobody is on my team");
        assertFalse(this.shows(Edit.user("a", "b").set(48, 4), you));
        this.world.team(this.viewer, GameTeamColors.RED);
        this.world.team(this.other, GameTeamColors.RED);
        assertTrue(this.shows(Edit.user("a", "b").set(48, 1), you));
        assertFalse(this.shows(Edit.user("a", "b").set(48, 4), you));
        this.world.team(this.other, GameTeamColors.BLUE);
        assertFalse(this.shows(Edit.user("a", "b").set(48, 1), you));
        assertTrue(this.shows(Edit.user("a", "b").set(48, 4), you));
    }

    @Test
    void petScopesAndBots() {
        RoomUnit mine = this.world.pet(40, 1);
        RoomUnit theirs = this.world.pet(41, 2);
        RoomUnit bot = this.world.bot(42);
        assertTrue(this.shows(Edit.user("a", "b"), mine));
        assertTrue(this.shows(Edit.user("a", "b"), bot));
        assertFalse(this.shows(Edit.user("a", "b").set(46, 0), mine), "pets off");
        assertFalse(this.shows(Edit.user("a", "b").set(47, 0), bot), "bots off");
        assertTrue(this.shows(Edit.user("a", "b").set(49, 1), mine));
        assertFalse(this.shows(Edit.user("a", "b").set(49, 1), theirs));
        assertFalse(this.shows(Edit.user("a", "b").set(49, 2), mine));
        assertTrue(this.shows(Edit.user("a", "b").set(49, 2), theirs));
        assertTrue(this.shows(Edit.user("a", "b").set(48, 3), bot), "the player scope is for players only");
    }

    @Test
    void floorAndWallFurni() {
        UserItem table = this.world.floor(300);
        UserItem poster = this.world.wall(301);
        this.world.item(50, 0, Edit.furni("a", "b").set(44, 0));
        assertEquals(
                1,
                WiredContextMenus.furniRows(this.world.room, this.viewer, table).size());
        assertTrue(WiredContextMenus.furniRows(this.world.room, this.viewer, poster)
                .isEmpty());
        this.world.extras.clear();
        this.world.item(51, 0, Edit.furni("a", "b").set(43, 0));
        assertTrue(
                WiredContextMenus.furniRows(this.world.room, this.viewer, table).isEmpty());
        assertEquals(
                1,
                WiredContextMenus.furniRows(this.world.room, this.viewer, poster)
                        .size());
    }

    // ---------------------------------------------------------------- rows

    @Test
    void rowsComeByStackHeightThenIdWithTheirTexts() {
        this.world.item(30, 1.5, Edit.user("c", "Third"));
        this.world.item(20, 0.0, Edit.user("b", "Hello %user%"));
        this.world.item(10, 0.0, Edit.user("a", "First"));
        this.world.item(5, 0.0, Edit.user("", "")); // inactive
        this.world.item(6, 0.0, Edit.furni("f", "Furni")); // other menu

        List<WiredContextMenuRow> rows = this.rowsFor(this.other.getRoomUnit());
        assertEquals(
                List.of(
                        new WiredContextMenuRow(10, "First", true),
                        new WiredContextMenuRow(20, "Hello user1", true),
                        new WiredContextMenuRow(30, "Third", true)),
                rows);
    }

    @Test
    void theButtonsTextGoesThroughTheWordFilter() {
        WordFilter filter = mock(WordFilter.class);
        when(filter.filter("Bad word", null)).thenReturn("Bobba word");
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getWordFilter()).thenReturn(filter);

        WiredExtraContextMenuItem item;
        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::gameEnvironment).thenReturn(environment);
            item = this.world.item(10, 0, Edit.user("a", "Bad word"));
        }

        assertEquals("a\tBobba word", item.data().stringParam());
    }

    @Test
    void aRunningGameKeepsTheMenus() {
        this.world.item(10, 0, Edit.user("a", "b"));
        this.world.team(this.viewer, GameTeamColors.RED);
        this.world.game(GameState.IDLE);
        assertEquals(1, this.rowsFor(this.other.getRoomUnit()).size());
        this.world.game(GameState.RUNNING);
        assertEquals(1, this.rowsFor(this.other.getRoomUnit()).size());
        assertTrue(WiredContextMenus.click(
                this.world.room, this.viewer, true, this.other.getRoomUnit().getId(), 10));
    }

    @Test
    void aFurniClickIsAnsweredOnlyWhenSomethingShows() {
        UserItem table = this.world.floor(300);
        assertNull(WiredContextMenus.furniClickRows(this.world.room, this.viewer, table), "no furni menu");
        this.world.item(10, 0, Edit.user("a", "b"));
        assertNull(WiredContextMenus.furniClickRows(this.world.room, this.viewer, table), "user menus only");
        this.world.item(11, 0, Edit.furni("f", "b").set(43, 0));
        assertNull(WiredContextMenus.furniClickRows(this.world.room, this.viewer, table), "nothing for floor");
        this.world.item(12, 0, Edit.furni("g", "Open"));
        assertEquals(
                List.of(new WiredContextMenuRow(12, "Open", true)),
                WiredContextMenus.furniClickRows(this.world.room, this.viewer, table));
    }

    @Test
    void wallFurniGoByTheirNegativeId() {
        UserItem table = this.world.floor(300);
        UserItem poster = this.world.wall(301);
        assertEquals(300, WiredContextMenus.wireIdOf(table));
        assertEquals(-301, WiredContextMenus.wireIdOf(poster));
        assertSame(table, WiredContextMenus.furniByWireId(this.world.room, 300));
        assertSame(poster, WiredContextMenus.furniByWireId(this.world.room, -301));
        assertNull(WiredContextMenus.furniByWireId(this.world.room, -300), "a floor furni is never negative");
        assertNull(WiredContextMenus.furniByWireId(this.world.room, 301), "a wall item is never positive");
        assertNull(WiredContextMenus.furniByWireId(this.world.room, Integer.MIN_VALUE));
        assertNull(WiredContextMenus.furniByWireId(this.world.room, 0));
    }

    @Test
    void unitsAreFoundByRoomIndex() {
        RoomUnit bot = this.world.bot(42);
        RoomUnit pet = this.world.pet(43, 1);
        assertSame(this.other.getRoomUnit(), WiredContextMenus.unitByIndex(this.world.room, 2));
        assertSame(bot, WiredContextMenus.unitByIndex(this.world.room, 42));
        assertSame(pet, WiredContextMenus.unitByIndex(this.world.room, 43));
        assertNull(WiredContextMenus.unitByIndex(this.world.room, 44));
    }

    @Test
    void theEnvironmentFlagsFollowTheActiveMenus() {
        assertEquals(List.of(false, false), this.environmentFlags());
        this.world.item(10, 0, Edit.user("", ""));
        assertEquals(List.of(false, false), this.environmentFlags(), "an inactive item is no menu");
        this.world.item(11, 0, Edit.furni("f", "b"));
        assertEquals(List.of(false, true), this.environmentFlags());
        this.world.item(12, 0, Edit.user("u", "b"));
        assertEquals(List.of(true, true), this.environmentFlags());
    }

    /** {@code hasClickUserWired} and {@code hasFurniContextMenu} of the room's environment packet. */
    private List<Boolean> environmentFlags() {
        ClientMessage body = ContextMenuRoom.read(new WiredEnvironmentComposer(this.world.room));
        try {
            boolean click = body.readBoolean();
            for (int i = body.readInt(); i > 0; i--) body.readString();
            for (int i = body.readInt(); i > 0; i--) body.readString();
            body.readBoolean();
            boolean furni = body.readBoolean();
            assertEquals(0, body.bytesAvailable());
            return List.of(click, furni);
        } finally {
            body.release();
        }
    }

    // ---------------------------------------------------------------- clicks and the trigger

    @Test
    void aClickRaisesTheButtonsEventWithClickerAndClickedUnit() {
        this.world.item(10, 0, Edit.user("wave", "Wave"));
        RoomUnit clicked = this.other.getRoomUnit();
        assertTrue(WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 10));

        WiredEvent event = this.raised.getFirst();
        assertEquals(WiredEvent.Type.CUSTOM, event.getType());
        assertEquals("context_menu:1:wave", event.getText().orElseThrow());
        assertSame(this.viewer.getRoomUnit(), event.getActor().orElseThrow());
        assertSame(clicked, event.getTargetUnit().orElseThrow());
        assertTrue(WiredContextMenus.isUnitClickEvent(event));
    }

    @Test
    void aFurniClickRaisesTheEventWithTheFurni() {
        UserItem poster = this.world.wall(301);
        this.world.item(10, 0, Edit.furni("open", "Open"));
        assertTrue(WiredContextMenus.click(this.world.room, this.viewer, false, -301, 10));

        WiredEvent event = this.raised.getFirst();
        assertEquals("context_menu:0:open", event.getText().orElseThrow());
        assertSame(poster, event.getSourceItem().orElseThrow());
        assertFalse(WiredContextMenus.isUnitClickEvent(event));
    }

    @Test
    void aClickIsCheckedAgain() {
        RoomUnit clicked = this.other.getRoomUnit();
        this.world.global(500, 1);
        this.world.item(10, 0, Edit.user("a", "b").predicate(Block.ENABLED, 0, 2, GLOBAL, "custom:500", 1, 1));
        this.world.item(11, 0, Edit.user("c", "d").set(48, 3)); // only me
        this.world.item(12, 0, Edit.furni("f", "e"));
        this.world.floor(300);

        this.world.globals.put(500, 2);
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 10), "disabled");
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 11), "hidden");
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 12), "furni item");
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, false, 300, 10), "unit item on furni");
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 99), "no item");
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, true, 77, 10), "no unit");
        assertFalse(WiredContextMenus.click(this.world.room, this.viewer, false, -300, 12), "floor id as wall");
        assertTrue(this.raised.isEmpty());

        this.world.globals.put(500, 1);
        assertTrue(WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 10));
        assertTrue(WiredContextMenus.click(this.world.room, this.viewer, false, 300, 12));
        assertEquals(2, this.raised.size());
    }

    @Test
    void theTriggerNeedsAButtonOfItsMenuAndMatchesOnlyIt() {
        WiredTriggerClickContextMenu trigger = this.world.trigger(60);
        WiredSettings unknown = new WiredSettings(new int[] {1}, "wave", new int[0], 0);
        unknown.setRoom(this.world.room);
        assertEquals(
                WiredTriggerClickContextMenu.INVALID_ITEM,
                assertThrows(WiredSaveRefusedException.class, () -> trigger.saveData(unknown, null))
                        .getMessage());

        this.world.item(10, 0, Edit.user("wave", "Wave"));
        this.world.item(11, 0, Edit.furni("open", "Open"));
        WiredSettings wrongMenu = new WiredSettings(new int[] {0}, "wave", new int[0], 0);
        wrongMenu.setRoom(this.world.room);
        assertThrows(WiredSaveRefusedException.class, () -> trigger.saveData(wrongMenu, null));
        WiredSettings empty = new WiredSettings(new int[] {1}, " ", new int[0], 0);
        empty.setRoom(this.world.room);
        assertTrue(trigger.saveData(empty, null), "a box may be set up before its menu exists");
        assertFalse(trigger.matches(trigger, this.event("context_menu:1:")));

        WiredSettings wave = new WiredSettings(new int[] {1}, " wave ", new int[0], 0);
        wave.setRoom(this.world.room);
        assertTrue(trigger.saveData(wave, null));
        assertEquals("wave", trigger.getButtonId());
        assertEquals(WiredContextMenuItemData.MENU_USER, trigger.getMenuType());

        assertTrue(trigger.matches(trigger, this.event("context_menu:1:wave")));
        assertFalse(trigger.matches(trigger, this.event("context_menu:0:wave")));
        assertFalse(trigger.matches(trigger, this.event("context_menu:1:wave2")));
        assertFalse(trigger.matches(
                trigger,
                WiredEvent.builder(WiredEvent.Type.USER_CLICKS_USER, this.world.room)
                        .actor(this.viewer.getRoomUnit())
                        .build()));

        WiredTriggerClickContextMenu blank = this.world.trigger(61);
        assertFalse(blank.matches(blank, this.event("context_menu:1:")), "an unconfigured trigger never fires");
    }

    private WiredEvent event(String text) {
        return WiredEvent.builder(WiredEvent.Type.CUSTOM, this.world.room)
                .actor(this.viewer.getRoomUnit())
                .text(text)
                .build();
    }

    @Test
    void theTriggerEditorListsTheRoomsButtons() {
        WiredExtraContextMenuItem wave = this.world.item(20, 1, Edit.user("wave", "Wave"));
        WiredExtraContextMenuItem open = this.world.item(10, 0, Edit.furni("open", "Open"));
        this.world.item(30, 0, Edit.user("", ""));
        assertEquals(List.of(open, wave), WiredContextMenus.buttons(this.world.room));

        ServerMessage out = new ServerMessage(1);
        WiredOfficialContexts.writeContextMenuOptions(out, WiredContextMenus.buttons(this.world.room));
        ClientMessage body = ContextMenuRoom.read(new Fixed(out));
        try {
            assertEquals(1, body.readInt());
            assertEquals(WiredOfficialContexts.CONTEXT_MENU_OPTIONS, body.readInt());
            assertEquals(2, body.readInt());
            assertEquals(10, body.readInt());
            assertEquals("open", body.readString());
            assertFalse(body.readBoolean());
            assertEquals(20, body.readInt());
            assertEquals("wave", body.readString());
            assertTrue(body.readBoolean());
            assertEquals(0, body.bytesAvailable());
        } finally {
            body.release();
        }
    }

    /** A composer that hands out a message written beforehand. */
    private static final class Fixed extends MessageComposer {
        private final ServerMessage message;

        Fixed(ServerMessage message) {
            this.message = message;
        }

        @Override
        protected ServerMessage composeInternal() {
            return this.message;
        }
    }

    @Test
    void clickedUnitSourceResolvesOnAUserMenuClick() {
        this.world.item(10, 0, Edit.user("wave", "Wave"));
        RoomUnit clicked = this.other.getRoomUnit();
        WiredContextMenus.click(this.world.room, this.viewer, true, clicked.getId(), 10);
        WiredEvent event = this.raised.getFirst();
        WiredContext ctx =
                new WiredContext(event, this.world.trigger(60), DefaultWiredServices.getInstance(), new WiredState(10));
        assertEquals(List.of(clicked), WiredSourceUtil.resolveUsers(ctx, WiredSourceUtil.SOURCE_CLICKED_USER));
    }
}
