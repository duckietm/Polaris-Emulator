package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.wiredofficial.WiredUnitClicks.Decision;
import polaris.hotel.wiredofficial.WiredUnitClicks.Packet;

/** One unit click reported as both ClickUser (10020) and WiredUserSelected (3122) fires the trigger once. */
class WiredUnitClicksTest {
    private final RoomUnit clicker = unit(1, RoomUnitType.USER);
    private final RoomUnit clicked = unit(2, RoomUnitType.USER);
    private int fired;
    private boolean blocks;

    private final WiredUnitClicks.Firing firing = (_, _, _) -> {
        this.fired++;
        return this.blocks;
    };

    private static RoomUnit unit(int id, RoomUnitType type) {
        RoomUnit unit = new RoomUnit();
        unit.setId(id);
        unit.setRoomUnitType(type);
        return unit;
    }

    private Decision click(Packet packet, long at) {
        return this.click(this.clicked, packet, at);
    }

    private Decision click(RoomUnit target, Packet packet, long at) {
        return WiredUnitClicks.click(null, this.clicker, target, packet, at, this.firing);
    }

    @Test
    void clickUserThenUserSelectedFiresOnceAndSharesTheDecision() {
        this.blocks = true;
        Decision first = this.click(Packet.CLICK_USER, 1_000);
        Decision second = this.click(Packet.USER_SELECTED, 1_200);

        assertEquals(1, this.fired);
        assertEquals(new Decision(true, true), first);
        assertEquals(new Decision(false, true), second);
    }

    @Test
    void userSelectedThenClickUserFiresOnceAndSharesTheDecision() {
        Decision first = this.click(Packet.USER_SELECTED, 1_000);
        this.blocks = true; // a later firing would block: the second packet must not fire
        Decision second = this.click(Packet.CLICK_USER, 1_900);

        assertEquals(1, this.fired);
        assertEquals(new Decision(true, false), first);
        assertEquals(new Decision(false, false), second);
    }

    @Test
    void aClientSendingOnlyClickUserFiresOnEveryClick() {
        this.blocks = true;
        assertEquals(new Decision(true, true), this.click(Packet.CLICK_USER, 1_000));
        assertEquals(new Decision(true, true), this.click(Packet.CLICK_USER, 1_100));
        assertEquals(new Decision(true, true), this.click(Packet.CLICK_USER, 1_200));
        assertEquals(3, this.fired);
    }

    @Test
    void aClientSendingOnlyUserSelectedFiresOnEveryClick() {
        assertTrue(this.click(Packet.USER_SELECTED, 1_000).fired());
        assertTrue(this.click(Packet.USER_SELECTED, 1_050).fired());
        assertEquals(2, this.fired);
    }

    @Test
    void theSecondPacketPairsOnlyOnce() {
        this.click(Packet.CLICK_USER, 1_000);
        assertFalse(this.click(Packet.USER_SELECTED, 1_100).fired());
        // The next click of the same pair, reported by 3122 first this time, fires again.
        assertTrue(this.click(Packet.USER_SELECTED, 1_200).fired());
        assertFalse(this.click(Packet.CLICK_USER, 1_250).fired());
        assertEquals(2, this.fired);
    }

    @Test
    void aSecondPacketAfterTheWindowIsANewClick() {
        this.click(Packet.CLICK_USER, 1_000);
        assertTrue(this.click(Packet.USER_SELECTED, 1_000 + WiredUnitClicks.PAIR_WINDOW_MS + 1)
                .fired());
        assertEquals(2, this.fired);
    }

    @Test
    void theSecondPacketAtTheEdgeOfTheWindowStillPairs() {
        this.click(Packet.CLICK_USER, 1_000);
        assertFalse(this.click(Packet.USER_SELECTED, 1_000 + WiredUnitClicks.PAIR_WINDOW_MS)
                .fired());
    }

    @Test
    void anotherClickedUnitIsAnotherClick() {
        this.click(Packet.CLICK_USER, 1_000);
        assertTrue(this.click(unit(3, RoomUnitType.USER), Packet.USER_SELECTED, 1_100)
                .fired());
        assertEquals(2, this.fired);
    }

    @Test
    void aBotClickedThroughClickUserLendsItsDecisionToUserSelected() {
        RoomUnit bot = unit(9, RoomUnitType.BOT);
        this.blocks = true;
        this.click(bot, Packet.CLICK_USER, 1_000);

        assertEquals(new Decision(false, true), WiredUnitClicks.reuse(this.clicker, bot, Packet.USER_SELECTED, 1_100));
        assertNull(WiredUnitClicks.reuse(this.clicker, bot, Packet.USER_SELECTED, 1_150), "consumed once");
    }

    @Test
    void reuseFindsNothingWithoutAnEarlierPacket() {
        assertNull(WiredUnitClicks.reuse(this.clicker, this.clicked, Packet.USER_SELECTED, 1_000));
        assertNull(WiredUnitClicks.reuse(null, this.clicked, Packet.USER_SELECTED, 1_000));
    }

    @Test
    void missingUnitsFireNothing() {
        assertEquals(
                new Decision(false, false),
                WiredUnitClicks.click(null, null, this.clicked, Packet.CLICK_USER, 1_000, this.firing));
        assertEquals(
                new Decision(false, false),
                WiredUnitClicks.click(null, this.clicker, null, Packet.CLICK_USER, 1_000, this.firing));
        assertEquals(0, this.fired);
    }

    @Test
    void aClockGoingBackwardsDoesNotPair() {
        this.click(Packet.CLICK_USER, 5_000);
        assertTrue(this.click(Packet.USER_SELECTED, 4_000).fired());
    }
}
