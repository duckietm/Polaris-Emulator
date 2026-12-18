package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.hotel.wired.protocol.WiredVariableTargets;
import polaris.hotel.wiredofficial.ContextMenuRoom.Edit;
import polaris.hotel.wiredofficial.WiredContextMenuItemData.Block;
import polaris.hotel.wiredofficial.WiredContextMenuItemData.Predicate;

/** The add-on's parameters as AIR's editor writes them, and the checks of a save that need no room. */
class WiredContextMenuItemDataTest {

    @Test
    void aNewBoxIsAnInactiveUserMenuForEverything() {
        WiredContextMenuItemData data = WiredContextMenuItemData.empty();
        assertFalse(data.isActive());
        assertTrue(data.isUserMenu());
        assertTrue(data.floor() && data.wall() && data.players() && data.pets() && data.bots());
        assertEquals(WiredContextMenuItemData.SCOPE_EVERYONE, data.playerScope());
        assertEquals(WiredContextMenuItemData.PET_ALL, data.petScope());
        assertEquals("\t", data.stringParam());
        assertEquals(WiredContextMenuItemData.INT_COUNT, data.intParams().length);
        for (String id : data.officialVariableIds()) assertEquals(WiredVariableIds.NONE, id);
        assertNull(data.shapeRefusal());
    }

    @Test
    void theDefaultsPointEveryPredicateAtAUserVariableEqualToAGlobal() {
        int[] ints = WiredContextMenuItemData.defaultIntParams();
        assertEquals(WiredContextMenuItemData.MENU_USER, ints[0]);
        for (int p = 0; p < 6; p++) {
            int offset = 1 + p * 7;
            assertEquals(0, ints[offset], "inactive");
            assertEquals(WiredVariableTargets.OFFICIAL_USER, ints[offset + 2]);
            assertEquals(1, ints[offset + 3], "=");
            assertEquals(WiredVariableTargets.OFFICIAL_GLOBAL, ints[offset + 6]);
        }
        for (int i = 43; i <= 47; i++) assertEquals(1, ints[i]);
        assertEquals(0, ints[48]);
        assertEquals(0, ints[49]);
    }

    @Test
    void theStringParamIsButtonIdTabText() {
        WiredContextMenuItemData data = WiredContextMenuItemData.fromSave(null, "wave\tSay hi", null, null);
        assertEquals("wave", data.buttonId());
        assertEquals("Say hi", data.buttonText());
        assertTrue(data.isActive());
        assertEquals("wave\tSay hi", data.stringParam());

        WiredContextMenuItemData noTab = WiredContextMenuItemData.fromSave(null, "wave", null, null);
        assertEquals("wave", noTab.buttonId());
        assertEquals("", noTab.buttonText());
    }

    @Test
    void fewerIntsArePaddedFromTheDefaults() {
        WiredContextMenuItemData data = WiredContextMenuItemData.fromSave(new int[] {0}, "a\tb", null, null);
        assertEquals(WiredContextMenuItemData.MENU_FURNI, data.menuType());
        assertTrue(data.floor() && data.wall());
        assertEquals(WiredVariableTargets.OFFICIAL_GLOBAL, data.intParams()[7]);
    }

    @Test
    void predicatesInterleaveVisibilityAndEnable() {
        Edit edit = Edit.user("a", "b")
                .predicate(Block.VISIBILITY, 0, 0, WiredVariableTargets.OFFICIAL_GLOBAL, "custom:10", 1, 0)
                .predicate(Block.ENABLED, 0, 2, WiredVariableTargets.OFFICIAL_USER, "custom:11", 5, 42)
                .reference(Block.ENABLED, 0, WiredVariableTargets.OFFICIAL_USER, "custom:12")
                .source(Block.ENABLED, 0, WiredSourceUtil.SOURCE_CLICKED_USER)
                .predicate(Block.VISIBILITY, 1, 1, WiredVariableTargets.OFFICIAL_GLOBAL, "custom:13", 1, 0)
                .predicate(Block.ENABLED, 2, 0, WiredVariableTargets.OFFICIAL_GLOBAL, "custom:14", 1, 0);
        assertEquals(1, edit.ints[8], "enable 0 starts at int 8");
        assertEquals(1, edit.ints[15], "visibility 1 starts at int 15");
        assertEquals(1, edit.ints[36], "enable 2 starts at int 36");
        WiredContextMenuItemData data = edit.data();

        Predicate enable = data.predicate(Block.ENABLED, 0);
        assertTrue(enable.active());
        assertEquals(2, enable.mode());
        assertEquals(WiredVariableTargets.OFFICIAL_USER, enable.target());
        assertEquals(5, enable.comparator());
        assertEquals(WiredContextMenuItemData.REFERENCE_VARIABLE, enable.referenceKind());
        assertEquals(42, enable.constant());
        assertEquals(WiredVariableTargets.OFFICIAL_USER, enable.referenceTarget());
        assertEquals("custom:11", enable.token());
        assertEquals("custom:12", enable.referenceToken());
        assertEquals(WiredSourceUtil.SOURCE_CLICKED_USER, enable.userSource());

        assertEquals("custom:10", data.predicate(Block.VISIBILITY, 0).token());
        assertEquals("custom:13", data.predicate(Block.VISIBILITY, 1).token());
        assertEquals(1, data.predicate(Block.VISIBILITY, 1).mode());
        assertEquals("custom:14", data.predicate(Block.ENABLED, 2).token());
        assertFalse(data.predicate(Block.VISIBILITY, 2).active());
    }

    @Test
    void theOfficialVariableIdsFollowEachSlotsTarget() {
        WiredContextMenuItemData data = Edit.user("a", "b")
                .predicate(Block.ENABLED, 0, 2, WiredVariableTargets.OFFICIAL_USER, "custom:11", 1, 0)
                .reference(Block.ENABLED, 0, WiredVariableTargets.OFFICIAL_GLOBAL, "custom:12")
                .data();
        String[] ids = data.officialVariableIds();
        assertEquals(WiredVariableIds.toWire(WiredVariableTargets.OFFICIAL_USER, "custom:11"), ids[2]);
        assertEquals(WiredVariableIds.toWire(WiredVariableTargets.OFFICIAL_GLOBAL, "custom:12"), ids[3]);
        assertEquals(WiredVariableIds.NONE, ids[0]);
        assertEquals(WiredVariableIds.NONE, ids[11]);
    }

    @Test
    void aFurniMenuReadsOnlyTheViewer() {
        Edit edit = Edit.furni("a", "b").source(Block.VISIBILITY, 0, WiredSourceUtil.SOURCE_CLICKED_USER);
        assertEquals(WiredSourceUtil.SOURCE_TRIGGER, edit.data().userSources()[0]);

        Edit user = Edit.user("a", "b").source(Block.VISIBILITY, 0, WiredSourceUtil.SOURCE_CLICKED_USER);
        assertEquals(WiredSourceUtil.SOURCE_CLICKED_USER, user.data().userSources()[0]);
        user.userSources[1] = 7; // any other source is the viewer
        assertEquals(WiredSourceUtil.SOURCE_TRIGGER, user.data().userSources()[1]);
    }

    @Test
    void storedDataRoundTrips() {
        WiredContextMenuItemData data = Edit.furni("open_door", "Open %user%")
                .set(WiredContextMenuItemData.WALL, 0)
                .predicate(Block.VISIBILITY, 1, 2, WiredVariableTargets.OFFICIAL_FURNI, "custom:9", 3, -4)
                .data();
        WiredContextMenuItemData back = WiredContextMenuItemData.fromJson(data.toJson());
        assertArrayEquals(data.intParams(), back.intParams());
        assertEquals(data.stringParam(), back.stringParam());
        assertArrayEquals(data.officialVariableIds(), back.officialVariableIds());
        assertArrayEquals(data.userSources(), back.userSources());
        assertFalse(back.wall());
    }

    @Test
    void unreadableOrUncheckedStoredDataIsAnUnconfiguredBox() {
        for (String json : new String[] {null, "", "0", "{not json", "{\"intParams\":\"x\"}", "[]"}) {
            WiredContextMenuItemData data = WiredContextMenuItemData.fromJson(json);
            assertFalse(data.isActive(), String.valueOf(json));
            assertArrayEquals(WiredContextMenuItemData.defaultIntParams(), data.intParams());
        }
        WiredContextMenuItemData bad =
                Edit.user("bad id!", "x").set(0, 7).data(); // stored rows that fail the checks show nothing
        assertFalse(WiredContextMenuItemData.fromJson(bad.toJson()).isActive());
    }

    // ---------------------------------------------------------------- save checks

    @Test
    void theButtonIdIsUpTo32LettersDigitsOrUnderscores() {
        assertNull(Edit.user("Wave_2", "x").data().shapeRefusal());
        assertNull(Edit.user("a".repeat(32), "x").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_ID,
                Edit.user("a".repeat(33), "x").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_ID,
                Edit.user("wave hi", "x").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_ID,
                Edit.user("wave-hi", "x").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_ID,
                Edit.user("wavé", "x").data().shapeRefusal());
    }

    @Test
    void aButtonNeedsAOneLineTextOfAtMost100Characters() {
        assertEquals(
                WiredContextMenuItemData.INVALID_TEXT, Edit.user("a", "").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_TEXT,
                Edit.user("a", "   ").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_TEXT,
                Edit.user("a", "x".repeat(101)).data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_TEXT,
                Edit.user("a", "x\ty").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_TEXT,
                Edit.user("a", "x\ny").data().shapeRefusal());
        assertEquals(
                WiredContextMenuItemData.INVALID_TEXT,
                Edit.user("a", "x\ry").data().shapeRefusal());
        assertNull(Edit.user("a", "x".repeat(100)).data().shapeRefusal());
        assertNull(Edit.user("", "").data().shapeRefusal(), "an inactive box may be saved empty");
    }

    @Test
    void restrictionsMustBeKnownAndLeaveSomethingToClick() {
        String invalid = WiredContextMenuItemData.INVALID_RESTRICTIONS;
        assertEquals(invalid, Edit.user("a", "b").set(0, 2).data().shapeRefusal());
        assertEquals(invalid, Edit.user("a", "b").set(44, 2).data().shapeRefusal());
        assertEquals(invalid, Edit.user("a", "b").set(47, -1).data().shapeRefusal());
        assertEquals(invalid, Edit.user("a", "b").set(48, 5).data().shapeRefusal());
        assertEquals(invalid, Edit.user("a", "b").set(48, -1).data().shapeRefusal());
        assertEquals(invalid, Edit.user("a", "b").set(49, 3).data().shapeRefusal());
        assertEquals(
                invalid,
                Edit.user("a", "b").set(45, 0).set(46, 0).set(47, 0).data().shapeRefusal(),
                "a user menu for no unit");
        assertEquals(invalid, Edit.furni("a", "b").set(43, 0).set(44, 0).data().shapeRefusal(), "no furni");
        assertNull(Edit.furni("a", "b").set(43, 0).data().shapeRefusal());
        assertNull(Edit.user("a", "b").set(45, 0).set(46, 0).data().shapeRefusal());
        assertNull(Edit.user("a", "b").set(48, 4).set(49, 2).data().shapeRefusal());
        assertNull(
                Edit.user("a", "b").set(43, 0).set(44, 0).data().shapeRefusal(),
                "furni kinds do not matter to a user menu");
    }
}
