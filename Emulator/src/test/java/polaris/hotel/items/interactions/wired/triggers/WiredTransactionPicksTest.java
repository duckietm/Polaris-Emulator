package polaris.hotel.items.interactions.wired.triggers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract;
import polaris.hotel.items.interactions.wired.effects.WiredEffectGiveCurrencyFromChest;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.protocol.WiredSourceFields;

/** The transaction triggers pick contracts, or the box of a transaction without one; no picks answer them all. */
class WiredTransactionPicksTest {
    private static final int CONTRACT = 5;
    private static final int GIVE_BOX = 6;
    private static final int CHAIR = 7;

    private static <T extends UserItem> T furni(Class<T> type, int id) {
        T item = mock(type);
        when(item.getId()).thenReturn(id);
        return item;
    }

    private static Room room() {
        Room room = mock(Room.class);
        InteractionWiredContract contract = furni(InteractionWiredContract.class, CONTRACT);
        WiredEffectGiveCurrencyFromChest box = furni(WiredEffectGiveCurrencyFromChest.class, GIVE_BOX);
        UserItem chair = furni(UserItem.class, CHAIR);
        when(room.getUserItem(CONTRACT)).thenReturn(contract);
        when(room.getUserItem(GIVE_BOX)).thenReturn(box);
        when(room.getUserItem(CHAIR)).thenReturn(chair);
        return room;
    }

    private static List<InteractionWiredTrigger> triggers() {
        Item base = mock(Item.class);
        return List.of(
                new WiredTriggerTransactionComplete(1, 1, base, "", 0, 0),
                new WiredTriggerTransactionFail(2, 1, base, "", 0, 0));
    }

    private static WiredSettings picking(Room room, int... picks) {
        WiredSettings settings = new WiredSettings(new int[0], "", picks, 0);
        settings.setRoom(room);
        return settings;
    }

    private static boolean matches(InteractionWiredTrigger trigger, Room room, int sourceId) {
        WiredEvent.Builder event = WiredEvent.builder(WiredEvent.Type.TRANSACTION_COMPLETE, room);
        UserItem source = room.getUserItem(sourceId);
        if (source != null) event.sourceItem(source);
        return trigger.matches(trigger, event.build());
    }

    @Test
    void withoutPicksEveryTransactionAnswersAndTheRowStaysEmpty() throws Exception {
        Room room = room();
        for (InteractionWiredTrigger trigger : triggers()) {
            assertTrue(matches(trigger, room, CONTRACT));
            assertTrue(matches(trigger, room, 0), "no furni on the event");
            assertEquals("", trigger.getWiredData());
            assertTrue(trigger.saveData(picking(room)));
            assertEquals("", trigger.getWiredData());
        }
    }

    @Test
    void thePicksNarrowItToTheirTransactionsAndSurviveAReload() throws Exception {
        Room room = room();
        for (InteractionWiredTrigger trigger : triggers()) {
            assertTrue(trigger.saveData(picking(room, GIVE_BOX, GIVE_BOX)));
            assertTrue(matches(trigger, room, GIVE_BOX));
            assertFalse(matches(trigger, room, CONTRACT));
            assertFalse(matches(trigger, room, 0));

            ResultSet row = mock(ResultSet.class);
            when(row.getString("wired_data")).thenReturn("{\"itemIds\":[5,null,5]}");
            trigger.loadWiredData(row, room);
            assertEquals("{\"itemIds\":[5]}", trigger.getWiredData());
            assertTrue(matches(trigger, room, CONTRACT));
            assertArrayEquals(new int[] {100}, WiredSourceFields.furniSources(trigger));

            trigger.onPickUp();
            assertTrue(matches(trigger, room, GIVE_BOX));
        }
    }

    @Test
    void anythingElseIsRefusedWithTheOfficialText() throws Exception {
        Room room = room();
        for (InteractionWiredTrigger trigger : triggers()) {
            trigger.saveData(picking(room, CONTRACT));
            WiredSaveRefusedException refused = assertThrows(
                    WiredSaveRefusedException.class, () -> trigger.saveData(picking(room, CONTRACT, CHAIR)));
            assertEquals("wiredfurni.error.require_contracts_or_trade_wired", refused.getMessage());
            assertEquals("{\"itemIds\":[5]}", trigger.getWiredData(), "a refused save changes nothing");
        }
    }
}
