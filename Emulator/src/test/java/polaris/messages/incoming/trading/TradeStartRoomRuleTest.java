package polaris.messages.incoming.trading;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomRightLevels;

class TradeStartRoomRuleTest {

    @Test
    void rightsOnlyRoomsTradeWhenEitherSideControlsTheRoomAsTheClientDecides() {
        // A rights holder (not only the owner) may trade, and a visitor may trade with someone who has rights.
        assertTrue(TradeStartEvent.roomAllowsTrade(1, RoomRightLevels.RIGHTS, RoomRightLevels.NONE));
        assertTrue(TradeStartEvent.roomAllowsTrade(1, RoomRightLevels.NONE, RoomRightLevels.OWNER));
        assertTrue(TradeStartEvent.roomAllowsTrade(1, RoomRightLevels.GUILD_ADMIN, RoomRightLevels.NONE));
        // A plain group member does not count, as in the client.
        assertFalse(TradeStartEvent.roomAllowsTrade(1, RoomRightLevels.GUILD_RIGHTS, RoomRightLevels.NONE));
        assertFalse(TradeStartEvent.roomAllowsTrade(1, RoomRightLevels.NONE, null));
    }

    @Test
    void closedAndOpenRooms() {
        assertFalse(TradeStartEvent.roomAllowsTrade(0, RoomRightLevels.OWNER, RoomRightLevels.OWNER));
        assertTrue(TradeStartEvent.roomAllowsTrade(2, RoomRightLevels.NONE, RoomRightLevels.NONE));
    }
}
