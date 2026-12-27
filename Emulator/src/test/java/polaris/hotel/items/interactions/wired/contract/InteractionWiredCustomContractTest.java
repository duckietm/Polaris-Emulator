package polaris.hotel.items.interactions.wired.contract;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract.Term;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomFurniVariableManager;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredServices;
import polaris.hotel.wired.core.WiredState;
import polaris.messages.incoming.wired.WiredSaveException;

/**
 * The custom contract in AIR's form (addon 20, {@code class_4234}): one payment element and one reward element, each
 * coins or furni, a fixed amount or a variable. Contracts our older free-form editor saved keep working, and move to
 * the official form only when it says exactly the same.
 */
class InteractionWiredCustomContractTest {

    private static InteractionWiredCustomContract contract() {
        return new InteractionWiredCustomContract(4, 1, null, "", 0, 0);
    }

    private static WiredSettings settings(int[] params, int[] picks, int[] picks2, String... variableIds) {
        WiredSettings settings = new WiredSettings(params, "", picks, 0);
        settings.setFurniIds2(picks2);
        settings.setVariableIds(variableIds);
        return settings;
    }

    private static WiredContext context(Room room) {
        return new WiredContext(
                WiredEvent.builder(WiredEvent.Type.CUSTOM, room).build(),
                null,
                mock(WiredServices.class),
                new WiredState(20));
    }

    private static UserItem furni(int id, int baseItemId) {
        Item base = mock(Item.class);
        when(base.getId()).thenReturn(baseItemId);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getName()).thenReturn("chair");
        UserItem item = mock(UserItem.class);
        when(item.getId()).thenReturn(id);
        when(item.getBaseItem()).thenReturn(base);
        return item;
    }

    @Test
    void onlyTheOfficialTenIntsAreTheOfficialForm() {
        assertTrue(InteractionWiredCustomContract.isOfficialParams(new int[] {1, 0, 0, 5, -10, 0, 0, 0, 1, -10}));
        assertFalse(InteractionWiredCustomContract.isOfficialParams(new int[] {-1, 1, 1, 0, -1, 0, 0, 5, 0}));
        assertFalse(
                InteractionWiredCustomContract.isOfficialParams(new int[] {3, 0, -1, 1, 0, -1, 2, 1, -1, 3}),
                "three flat terms of the oldest editor");
    }

    @Test
    void savesAndSendsBackTheOfficialForm() throws Exception {
        InteractionWiredCustomContract contract = contract();

        contract.saveData(
                settings(new int[] {1, 1, 0, 3, -10, 1, 0, 1, 1, -20}, new int[] {51}, new int[] {}, "", "77"), null);

        assertTrue(contract.isOfficialForm());
        assertArrayEquals(new int[] {1, 1, 0, 3, -10, 1, 0, 1, 1, -20}, contract.officialParams());
        assertArrayEquals(new String[] {"n", "ctx:77"}, contract.officialVariableIds());
        assertArrayEquals(new int[] {100, 101, 200, 200}, contract.officialFurniSources());

        InteractionWiredCustomContract reloaded = contract();
        reloaded.applyWiredData(contract.getWiredData());
        assertTrue(reloaded.isOfficialForm());
        assertArrayEquals(contract.officialParams(), reloaded.officialParams());
        assertArrayEquals(new String[] {"n", "ctx:77"}, reloaded.officialVariableIds());
    }

    @Test
    void anAmountFromAVariableNeedsTheVariable() {
        assertThrows(
                WiredSaveException.class,
                () -> contract()
                        .saveData(
                                settings(new int[] {1, 0, 1, 1, -10, 0, 0, 0, 1, -10}, new int[0], new int[0]), null));
    }

    @Test
    void theElementsBecomeThisRunsTerms() throws Exception {
        InteractionWiredCustomContract contract = contract();
        contract.saveData(
                settings(new int[] {1, 1, 0, 3, -10, 1, 0, 0, 250_000, -10}, new int[] {51}, new int[0]), null);
        Room room = mock(Room.class);
        UserItem chair = furni(51, 900);
        when(room.getUserItem(51)).thenReturn(chair);

        List<List<Term>> give = contract.giveRulesFor(context(room), room);
        List<Term> get = contract.getRuleFor(context(room), room);

        assertEquals(1, give.size());
        Term paid = give.getFirst().getFirst();
        assertTrue(paid.isFurni());
        assertEquals(900, paid.baseItemId);
        assertEquals(3, paid.amount);
        assertEquals(1, get.size());
        assertEquals(InteractionWiredContract.CURRENCY_CREDITS, get.getFirst().currencyType);
        assertEquals(100_000, get.getFirst().amount, "held to the official 100000");
    }

    @Test
    void aFurniElementWithoutFurniCannotRun() throws Exception {
        InteractionWiredCustomContract contract = contract();
        contract.saveData(settings(new int[] {1, 1, 0, 3, -10, 0, 0, 0, 1, -10}, new int[] {51}, new int[0]), null);
        Room room = mock(Room.class);

        assertNull(contract.giveRulesFor(context(room), room), "the picked furni is gone");
        assertEquals(List.of(), contract.getRuleFor(context(room), room), "the reward is off");
    }

    @Test
    void aFreeFormContractTheOfficialFormCanSayOpensInIt() {
        InteractionWiredCustomContract contract = contract();
        String stored = "{\"giveRules\":[[{\"direction\":0,\"currencyType\":-1,\"amount\":5}]],"
                + "\"getRule\":[{\"direction\":1,\"currencyType\":-1,\"amount\":2},"
                + "{\"direction\":1,\"currencyType\":-1,\"amount\":3}]}";
        contract.applyWiredData(stored);
        String reloaded = contract.getWiredData();

        assertTrue(contract.showsOfficialForm());
        assertFalse(contract.isOfficialForm(), "kept as stored until it is saved again");
        assertArrayEquals(new int[] {1, 0, 0, 5, -10, 1, 0, 0, 5, -10}, contract.officialParams());
        assertArrayEquals(new int[] {100, 101, 200, 200}, contract.officialFurniSources());
        assertEquals(reloaded, contract.getWiredData());
        assertEquals(5, contract.giveRulesFor(null, null).getFirst().getFirst().amount);
        assertEquals(
                5,
                contract.getRuleFor(null, null).stream()
                        .mapToInt(term -> term.amount)
                        .sum(),
                "it runs on its stored rules, which pay the same");
    }

    @Test
    void aFreeFormContractTheOfficialFormCannotSayKeepsItsShapeAndEditor() {
        String[] unrepresentable = {
            "{\"giveRules\":[[{\"direction\":0,\"currencyType\":-1,\"amount\":5}],"
                    + "[{\"direction\":0,\"currencyType\":-1,\"amount\":6}]]}",
            "{\"giveRules\":[[{\"direction\":0,\"currencyType\":5,\"amount\":5}]]}",
            "{\"giveRules\":[[{\"direction\":0,\"kind\":1,\"baseItemId\":10,\"amount\":1}]]}",
            "{\"giveRules\":[[{\"direction\":0,\"currencyType\":-1,\"amount\":5},"
                    + "{\"direction\":0,\"kind\":1,\"baseItemId\":10,\"amount\":1}]]}",
            "{\"giveRules\":[[{\"direction\":0,\"currencyType\":-1,\"amount\":5}]],\"chestIds\":[42]}"
        };
        for (String stored : unrepresentable) {
            InteractionWiredCustomContract contract = contract();
            contract.applyWiredData(stored);

            assertFalse(contract.showsOfficialForm(), stored);
            assertEquals(-1, contract.buildRuleParams()[0], "the free-form editor's params");
            assertArrayEquals(new int[0], contract.officialFurniSources());
        }
    }

    @Test
    void aFreeFormContractWhoseChestsMovedOpensInTheOfficialForm() {
        InteractionWiredCustomContract contract = contract();
        contract.applyWiredData(
                "{\"giveRules\":[[{\"direction\":0,\"currencyType\":-1,\"amount\":5}]],\"chestIds\":[42]}");
        assertTrue(contract.editableOnceChestsMove(null));

        contract.getChestIds().clear();

        assertTrue(contract.showsOfficialForm());
    }

    @Test
    void theFreeFormEditorStillSaves() throws Exception {
        InteractionWiredCustomContract contract = contract();
        contract.saveData(
                settings(new int[] {-1, 2, 1, 0, -1, 0, 0, 5, 1, 0, 5, 0, 0, 9, 0}, new int[0], new int[0]), null);

        assertFalse(contract.isOfficialForm());
        assertEquals(2, contract.getGiveRules().size());
        assertEquals(9, contract.getGiveRules().get(1).getFirst().amount);
    }

    @Test
    void anAmountCanBeReadOnTheFurniEitherReferenceNames() throws Exception {
        InteractionWiredCustomContract contract = contract();
        WiredSettings settings = settings(
                new int[] {1, 0, 1, 1, 0, 1, 0, 1, 1, 0}, new int[] {51}, new int[] {52}, "furni:7", "furni:7");
        settings.setFurniSourceTypes(new int[] {100, 101, 100, 101});
        settings.setUserSourceTypes(new int[] {0, 201});
        contract.saveData(settings, null);

        InteractionWiredCustomContract reloaded = contract();
        reloaded.applyWiredData(contract.getWiredData());
        assertArrayEquals(new int[] {1, 0, 1, 1, 0, 1, 0, 1, 1, 0}, reloaded.officialParams(), "furni targets stay");
        assertArrayEquals(new int[] {100, 101, 100, 101}, reloaded.officialFurniSources());
        assertArrayEquals(new int[] {0, 201}, reloaded.officialUserSources());

        Room room = mock(Room.class);
        UserItem pays = furni(51, 900);
        UserItem gives = furni(52, 901);
        when(room.getUserItem(51)).thenReturn(pays);
        when(room.getUserItem(52)).thenReturn(gives);
        RoomFurniVariableManager variables = mock(RoomFurniVariableManager.class);
        when(variables.getDefinitionInfo(7)).thenReturn(mock(WiredVariableDefinitionInfo.class));
        when(variables.hasVariable(51, 7)).thenReturn(true);
        when(variables.hasVariable(52, 7)).thenReturn(true);
        when(variables.getCurrentValue(51, 7)).thenReturn(4);
        when(variables.getCurrentValue(52, 7)).thenReturn(9);
        when(room.getFurniVariableManager()).thenReturn(variables);

        assertEquals(4, reloaded.giveRulesFor(context(room), room).getFirst().getFirst().amount);
        assertEquals(9, reloaded.getRuleFor(context(room), room).getFirst().amount);
    }
}
