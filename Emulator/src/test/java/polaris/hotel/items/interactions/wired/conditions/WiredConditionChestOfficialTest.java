package polaris.hotel.items.interactions.wired.conditions;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredCondition;
import polaris.hotel.items.interactions.wired.WiredComparison;
import polaris.hotel.items.interactions.wired.WiredLegacyWireReader;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.chest.ChestFurniStoredItem;
import polaris.hotel.items.interactions.wired.chest.ChestStorage;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomFurniVariableManager;
import polaris.hotel.rooms.variables.RoomVariableManager;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredServices;
import polaris.hotel.wired.core.WiredState;
import polaris.hotel.wired.core.WiredValueVariable;

/**
 * Chest Has Items (45) and Chest Has Item Types (46) as AIR's ChestHasAmount: ints [value, valueIsVariable, target
 * (0 furni, 1 user, -10 global, -20 context), comparison], the variable as the first variable id; 46 picks its item
 * types first and its chests second.
 */
class WiredConditionChestOfficialTest {
    private static final int CHEST = 1;
    private static final int TYPE_FURNI = 2;
    private static final int TYPE_BASE = 900;
    private static final int VARIABLE = 7;

    /** A room with a wired chest holding 2 coins and 3 furni, 2 of them of {@link #TYPE_BASE}. */
    private static Room room() {
        Room room = WiredConditionTestSupport.room(1);
        InteractionWiredChest chest = mock(InteractionWiredChest.class);
        ChestStorage contents = mock(ChestStorage.class);
        when(chest.answersWired()).thenReturn(true);
        when(chest.getContents()).thenReturn(contents);
        when(contents.total(ChestStorage.KIND_CURRENCY)).thenReturn(2);
        when(contents.total(ChestStorage.KIND_FURNI)).thenReturn(3);
        when(contents.count(ChestStorage.KIND_FURNI, TYPE_BASE)).thenReturn(2);
        when(room.getUserItem(CHEST)).thenReturn(chest);

        UserItem typeFurni = mock(UserItem.class);
        Item typeBase = mock(Item.class);
        when(typeBase.getId()).thenReturn(TYPE_BASE);
        when(typeFurni.getBaseItem()).thenReturn(typeBase);
        when(room.getUserItem(TYPE_FURNI)).thenReturn(typeFurni);

        RoomVariableManager globals = mock(RoomVariableManager.class);
        when(globals.getDefinitionInfo(VARIABLE)).thenReturn(mock(WiredVariableDefinitionInfo.class));
        when(globals.getCurrentValue(VARIABLE)).thenReturn(5);
        when(room.getRoomVariableManager()).thenReturn(globals);
        return room;
    }

    private static boolean save(InteractionWiredCondition box, Room room, WiredSettings settings) {
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getInt("hotel.wired.furni.selection.count")).thenReturn(5);
        RoomManager rooms = mock(RoomManager.class);
        when(rooms.getRoom(anyInt())).thenReturn(room);
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getRoomManager()).thenReturn(rooms);
        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(config);
            platform.when(WiredPlatform::gameEnvironment).thenReturn(environment);
            return box.saveData(settings);
        }
    }

    private static WiredSettings settings(int[] ints, String[] variableIds, int[] picks, int[] picks2) {
        WiredSettings settings = new WiredSettings(ints, "", picks, 0);
        settings.setVariableIds(variableIds);
        settings.setFurniIds2(picks2);
        return settings;
    }

    private static void load(InteractionWiredCondition box, Room room, String json) throws Exception {
        ResultSet set = mock(ResultSet.class);
        when(set.getString("wired_data")).thenReturn(json);
        box.loadWiredData(set, room);
    }

    @Test
    void chestHasItemsReadsAVariableOnAnyOfficialTarget() {
        Room room = room();
        WiredConditionChestHasItems box =
                new WiredConditionChestHasItems(10, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        // 5 contents compared to the global variable (5): "=" passes, ">" does not.
        assertTrue(save(
                box,
                room,
                settings(
                        new int[] {0, 1, WiredValueVariable.TARGET_GLOBAL, WiredComparison.EQUAL},
                        new String[] {String.valueOf(VARIABLE)},
                        new int[] {CHEST},
                        new int[0])));
        WiredLegacyWireReader wire = WiredLegacyWireReader.read(box, room);
        assertArrayEquals(new int[] {0, 1, -10, WiredComparison.EQUAL}, wire.intParams);
        assertEquals("", wire.stringParam);
        assertArrayEquals(new String[] {"room:" + VARIABLE}, box.officialVariableIds());
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));

        assertTrue(save(
                box,
                room,
                settings(
                        new int[] {0, 1, WiredValueVariable.TARGET_CONTEXT, WiredComparison.GREATER},
                        new String[] {String.valueOf(VARIABLE)},
                        new int[] {CHEST},
                        new int[0])));
        assertArrayEquals(
                new int[] {0, 1, -20, WiredComparison.GREATER}, WiredLegacyWireReader.read(box, room).intParams);
        // No context variable in this run: the condition fails rather than guess.
        assertFalse(box.evaluate(WiredConditionTestSupport.context(room, null)));
    }

    @Test
    void chestHasItemsLoadsTheUserAndRoomChoiceOfOlderBoxes() throws Exception {
        Room room = room();
        WiredConditionChestHasItems box =
                new WiredConditionChestHasItems(11, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        load(
                box,
                room,
                "{\"amount\":4,\"comparison\":5,\"chestIds\":[1],\"amountMode\":1,\"amountTarget\":0,"
                        + "\"amountVariableToken\":\"custom:7\"}");
        assertArrayEquals(new int[] {4, 1, 1, 5}, WiredLegacyWireReader.read(box, room).intParams);
        assertArrayEquals(new String[] {"user:7"}, box.officialVariableIds());

        // The oldest boxes have a typed amount only; their missing target reads as before (the user's).
        load(box, room, "{\"amount\":4,\"comparison\":5,\"chestIds\":[1]}");
        assertArrayEquals(new int[] {4, 0, 1, 5}, WiredLegacyWireReader.read(box, room).intParams);
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));

        // An older client sent the token in the string.
        assertTrue(save(
                box,
                room,
                new WiredSettings(new int[] {0, 1, 1, WiredComparison.EQUAL}, "custom:7", new int[] {CHEST}, 0)));
        assertArrayEquals(new String[] {"user:7"}, box.officialVariableIds());
    }

    @Test
    void chestHasItemsReadsItsChestsFromTheOfficialSourceSlot() throws Exception {
        Room room = room();
        UserItem chest = room.getUserItem(CHEST);
        WiredConditionChestHasItems box =
                new WiredConditionChestHasItems(14, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);

        // Picks (the default): the picked chest holds 5.
        assertTrue(save(
                box,
                room,
                settings(new int[] {5, 0, -10, WiredComparison.EQUAL}, new String[0], new int[] {CHEST}, new int[0])));
        assertArrayEquals(new int[] {100, 0}, box.officialFurniSources());
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));

        // The trigger: the chest the event happened on, with nothing picked.
        assertTrue(save(
                box,
                room,
                withSources(
                        settings(new int[] {5, 0, -10, WiredComparison.EQUAL}, new String[0], new int[0], new int[0]),
                        0)));
        assertArrayEquals(new int[] {0, 0}, box.officialFurniSources());
        WiredContext onChest = new WiredContext(
                WiredEvent.builder(WiredEvent.Type.CUSTOM, room)
                        .sourceItem(chest)
                        .build(),
                null,
                mock(WiredServices.class),
                new WiredState(20));
        assertTrue(box.evaluate(onChest));

        // Compared above its 5, the trigger's chest fails: it is what is counted.
        assertTrue(save(
                box,
                room,
                withSources(
                        settings(
                                new int[] {6, 0, -10, WiredComparison.GREATER_EQUAL},
                                new String[0],
                                new int[0],
                                new int[0]),
                        0)));
        assertFalse(box.evaluate(onChest));

        // The source survives a reload; a box saved before the slot keeps reading its picks.
        load(box, room, box.getWiredData());
        assertArrayEquals(new int[] {0, 0}, box.officialFurniSources());
        load(box, room, "{\"amount\":5,\"comparison\":1,\"chestIds\":[1],\"valueTarget\":-10}");
        assertArrayEquals(new int[] {100, 0}, box.officialFurniSources());
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));
    }

    private static WiredSettings withSources(WiredSettings settings, int... furniSources) {
        settings.setFurniSourceTypes(furniSources);
        return settings;
    }

    @Test
    void chestHasItemTypesCountsThePickedTypesInTheSecondPicks() {
        Room room = room();
        WiredConditionChestHasItemType box =
                new WiredConditionChestHasItemType(12, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        assertTrue(save(
                box,
                room,
                settings(
                        new int[] {2, 0, WiredValueVariable.TARGET_GLOBAL, WiredComparison.EQUAL},
                        new String[0],
                        new int[] {TYPE_FURNI},
                        new int[] {CHEST})));
        WiredLegacyWireReader wire = WiredLegacyWireReader.read(box, room);
        assertArrayEquals(new int[] {TYPE_FURNI}, wire.furniIds);
        assertArrayEquals(new int[] {2, 0, -10, WiredComparison.EQUAL}, wire.intParams);
        assertArrayEquals(new int[] {CHEST}, box.officialFurniIds2());
        assertArrayEquals(new int[] {100, 101, 0}, box.officialFurniSources());
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));

        // The same picks against the global variable (5): 2 < 5.
        assertTrue(save(
                box,
                room,
                settings(
                        new int[] {0, 1, WiredValueVariable.TARGET_GLOBAL, WiredComparison.LESS},
                        new String[] {String.valueOf(VARIABLE)},
                        new int[] {TYPE_FURNI},
                        new int[] {CHEST})));
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));

        // A picked chest that is not a chest is refused.
        when(room.getUserItem(3)).thenReturn(mock(UserItem.class));
        org.junit.jupiter.api.Assertions.assertThrows(
                polaris.hotel.items.interactions.wired.WiredSaveRefusedException.class,
                () -> save(
                        box,
                        room,
                        settings(new int[] {1, 0, -10, 5}, new String[0], new int[] {TYPE_FURNI}, new int[] {3})));
    }

    @Test
    void chestHasItemTypesKeepsTheTypedTypeOfAnOlderBox() throws Exception {
        Room room = room();
        WiredConditionChestHasItemType box =
                new WiredConditionChestHasItemType(13, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        // [baseItemId, amount, comparison] and the chests as picks, from before the official layout.
        load(box, room, "{\"baseItemId\":900,\"amount\":2,\"comparison\":5,\"chestIds\":[1]}");
        WiredLegacyWireReader wire = WiredLegacyWireReader.read(box, room);
        assertArrayEquals(new int[0], wire.furniIds);
        assertArrayEquals(new int[] {2, 0, -10, 5}, wire.intParams);
        assertArrayEquals(new int[] {CHEST}, box.officialFurniIds2());
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));

        // Saved again without picked types, the typed type stays; with picked types, they take over.
        assertTrue(save(box, room, settings(new int[] {3, 0, -10, 5}, new String[0], new int[0], new int[] {CHEST})));
        assertEquals(TYPE_BASE, box.getLegacyBaseItemId());
        assertFalse(box.evaluate(WiredConditionTestSupport.context(room, null)));
        assertTrue(save(
                box, room, settings(new int[] {2, 0, -10, 5}, new String[0], new int[] {TYPE_FURNI}, new int[] {CHEST
                })));
        assertEquals(0, box.getLegacyBaseItemId());
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));
    }

    private static final int COUNTER = 30;

    /** A furni variable {@link #VARIABLE} with {@code value} on one furni. */
    private static void furniVariable(Room room, int itemId, int value) {
        UserItem holder = room.getUserItem(itemId);
        if (holder == null) {
            holder = mock(UserItem.class);
            when(room.getUserItem(itemId)).thenReturn(holder);
        }
        when(holder.getId()).thenReturn(itemId);
        RoomFurniVariableManager variables = mock(RoomFurniVariableManager.class);
        when(variables.getDefinitionInfo(VARIABLE)).thenReturn(mock(WiredVariableDefinitionInfo.class));
        when(variables.hasVariable(itemId, VARIABLE)).thenReturn(true);
        when(variables.getCurrentValue(itemId, VARIABLE)).thenReturn(value);
        when(room.getFurniVariableManager()).thenReturn(variables);
    }

    @Test
    void chestHasItemsReadsAFurniVariableOnTheReferencedPicks() throws Exception {
        Room room = room();
        furniVariable(room, COUNTER, 5);
        WiredConditionChestHasItems box =
                new WiredConditionChestHasItems(15, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        WiredSettings settings = settings(
                new int[] {0, 1, WiredValueVariable.TARGET_FURNI, WiredComparison.EQUAL},
                new String[] {"furni:" + VARIABLE},
                new int[] {CHEST},
                new int[] {COUNTER});
        settings.setFurniSourceTypes(new int[] {100, 101});
        settings.setUserSourceTypes(new int[] {201});
        assertTrue(save(box, room, settings));
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)), "5 in the chest, 5 on the counter");

        WiredConditionChestHasItems reloaded =
                new WiredConditionChestHasItems(15, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        load(reloaded, room, box.getWiredData());
        assertArrayEquals(new int[] {100, 101}, reloaded.officialFurniSources());
        assertArrayEquals(new int[] {201}, reloaded.officialUserSources());
        assertTrue(reloaded.officialVariableIds()[0].startsWith("furni:"), "the id names the target it is read on");
        assertTrue(reloaded.evaluate(WiredConditionTestSupport.context(room, null)));

        settings.setFurniSourceTypes(new int[] {100, 0});
        assertTrue(save(box, room, settings));
        assertFalse(
                box.evaluate(WiredConditionTestSupport.context(room, null)),
                "read on the trigger, as a box from before the slot: there is none here");
    }

    @Test
    void chestHasItemTypesReadsAFurniVariableOnEitherPickList() {
        Room room = room();
        furniVariable(room, TYPE_FURNI, 2);
        WiredConditionChestHasItemType box =
                new WiredConditionChestHasItemType(16, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        WiredSettings settings = settings(
                new int[] {0, 1, WiredValueVariable.TARGET_FURNI, WiredComparison.EQUAL},
                new String[] {"furni:" + VARIABLE},
                new int[] {TYPE_FURNI},
                new int[] {CHEST});
        settings.setFurniSourceTypes(new int[] {100, 101, 100});
        assertTrue(save(box, room, settings));
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)), "the type furni holds the 2");

        settings.setFurniSourceTypes(new int[] {100, 101, 101});
        assertTrue(save(box, room, settings));
        assertFalse(box.evaluate(WiredConditionTestSupport.context(room, null)), "the chest has no such variable");
    }

    @Test
    void aPickedPosterCountsOnlyThatPoster() throws Exception {
        Room room = room();
        int posterBase = 950;
        UserItem poster = mock(UserItem.class);
        Item base = mock(Item.class);
        when(base.getId()).thenReturn(posterBase);
        when(base.getType()).thenReturn(FurnitureType.WALL);
        when(base.getName()).thenReturn("poster");
        when(poster.getBaseItem()).thenReturn(base);
        when(poster.getExtradata()).thenReturn("12");
        when(room.getUserItem(4)).thenReturn(poster);
        ChestStorage contents = ((InteractionWiredChest) room.getUserItem(CHEST)).getContents();
        when(contents.count(ChestStorage.KIND_FURNI, posterBase)).thenReturn(3);
        when(contents.furniItems())
                .thenReturn(
                        List.of(posterRow(posterBase, "12"), posterRow(posterBase, "7"), posterRow(posterBase, "12")));

        WiredConditionChestHasItemType box =
                new WiredConditionChestHasItemType(17, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        assertTrue(save(
                box,
                room,
                settings(new int[] {2, 0, -10, WiredComparison.EQUAL}, new String[0], new int[] {4}, new int[] {CHEST
                })));
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)), "two of poster 12, not all three");

        load(box, room, "{\"baseItemId\":950,\"typeItemIds\":[4],\"amount\":3,\"comparison\":1,\"chestIds\":[1]}");
        assertTrue(
                box.evaluate(WiredConditionTestSupport.context(room, null)),
                "the typed type of an older box still counts every poster, once");
    }

    @Test
    void eachChestIsComparedOnItsOwn() throws Exception {
        Room room = room();
        InteractionWiredChest second = mock(InteractionWiredChest.class);
        ChestStorage contents = mock(ChestStorage.class);
        when(second.answersWired()).thenReturn(true);
        when(second.getContents()).thenReturn(contents);
        when(contents.total(ChestStorage.KIND_FURNI)).thenReturn(1);
        when(room.getUserItem(5)).thenReturn(second);
        WiredConditionChestHasItems box =
                new WiredConditionChestHasItems(18, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);

        load(box, room, "{\"amount\":5,\"comparison\":5,\"chestIds\":[1,5],\"valueTarget\":-10,\"quantifier\":0}");
        assertFalse(box.evaluate(WiredConditionTestSupport.context(room, null)), "one chest holds 1, not 5");
        load(box, room, "{\"amount\":5,\"comparison\":5,\"chestIds\":[1,5],\"valueTarget\":-10,\"quantifier\":1}");
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)), "at least one chest holds 5");
        load(box, room, "{\"amount\":6,\"comparison\":1,\"chestIds\":[1,5],\"valueTarget\":-10,\"quantifier\":1}");
        assertFalse(box.evaluate(WiredConditionTestSupport.context(room, null)), "the chests are not added up");
    }

    @Test
    void eachPickedTypeIsComparedOnItsOwn() throws Exception {
        Room room = room();
        UserItem other = mock(UserItem.class);
        Item otherBase = mock(Item.class);
        when(otherBase.getId()).thenReturn(901);
        when(other.getBaseItem()).thenReturn(otherBase);
        when(room.getUserItem(6)).thenReturn(other);
        WiredConditionChestHasItemType box =
                new WiredConditionChestHasItemType(19, 1, WiredConditionTestSupport.boxBase(), "", 0, 0);
        String saved = "{\"typeItemIds\":[2,6],\"amount\":1,\"comparison\":5,\"chestIds\":[1],\"valueTarget\":-10,";

        load(box, room, saved + "\"quantifier\":0}");
        assertFalse(box.evaluate(WiredConditionTestSupport.context(room, null)), "none of the second type");
        load(box, room, saved + "\"quantifier\":1}");
        assertTrue(box.evaluate(WiredConditionTestSupport.context(room, null)));
    }

    private static ChestFurniStoredItem posterRow(int baseId, String posterId) {
        ChestFurniStoredItem row = new ChestFurniStoredItem();
        row.wallItem = true;
        row.baseItemId = baseId;
        row.legacyPosterId = posterId;
        return row;
    }
}
