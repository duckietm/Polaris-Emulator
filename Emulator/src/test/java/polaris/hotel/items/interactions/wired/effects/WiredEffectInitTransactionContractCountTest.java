package polaris.hotel.items.interactions.wired.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.base;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.row;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.items.ChestPolicy;
import polaris.hotel.items.interactions.wired.chest.ChestTransactionFailures;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChestCurrency;
import polaris.hotel.items.interactions.wired.chest.WiredTradingManager;
import polaris.hotel.items.interactions.wired.chest.WiredTradingSession;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract.Term;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomWiredRuntime;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredEvent;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.rooms.items.WiredTransactionFailComposer;

/** AIR's Initiate Transaction runs exactly one contract; anything else fails with reason 21. */
class WiredEffectInitTransactionContractCountTest {
    private final List<WiredEvent> events = new ArrayList<>();
    private final Room room = mock(Room.class);
    private final RoomUnit unit = mock(RoomUnit.class);
    private final User user = WiredEffectTestFixtures.user("Trader", this.unit);

    WiredEffectInitTransactionContractCountTest() {
        when(this.room.getLayout()).thenReturn(mock(RoomLayout.class));
        when(this.room.getUser(this.unit)).thenReturn(this.user);
        for (int id : new int[] {5, 6}) {
            InteractionWiredContract contract = mock(InteractionWiredContract.class);
            when(contract.getId()).thenReturn(id);
            when(this.room.getUserItem(id)).thenReturn(contract);
        }
        InteractionWiredContract payment = mock(InteractionWiredContract.class);
        when(payment.getId()).thenReturn(7);
        when(payment.contractType()).thenReturn(InteractionWiredContract.TYPE_PAYMENT);
        when(payment.giveRulesFor(any(), any()))
                .thenReturn(List.of(List.of(Term.currency(InteractionWiredContract.DIR_PAY, -1, 30))));
        when(payment.getRuleFor(any(), any())).thenReturn(List.of());
        when(payment.getReceiveText()).thenReturn("");
        when(this.room.getUserItem(7)).thenReturn(payment);
    }

    private WiredEffectInitTransaction box(String contractIds) throws Exception {
        WiredEffectInitTransaction box = new WiredEffectInitTransaction(1, 1, base(), "", 0, 0) {
            @Override
            void dispatch(WiredEvent event) {
                WiredEffectInitTransactionContractCountTest.this.events.add(event);
            }
        };
        box.loadWiredData(row("{\"contractIds\":" + contractIds + ",\"chestIds\":[]}"), null);
        return box;
    }

    private void run(WiredEffectInitTransaction box) {
        box.execute(WiredEffectTestFixtures.context(this.room, this.unit));
    }

    private void assertFailedWith21() {
        assertEquals(1, this.events.size());
        assertEquals(WiredEvent.Type.TRANSACTION_FAIL, this.events.getFirst().getType());
        assertEquals(
                ChestTransactionFailures.MISCONFIG_TOO_MANY_OR_NO_CONTRACTS,
                this.events.getFirst().getTransactionFailureReason());

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.user.getClient()).sendResponse(sent.capture());
        assertTrue(sent.getValue() instanceof WiredTransactionFailComposer);
        assertEquals(21, ((WiredTransactionFailComposer) sent.getValue()).getReason());
    }

    @Test
    void severalContractsAreNoLongerPooledAndFailWith21() throws Exception {
        this.run(this.box("[5,6]"));

        this.assertFailedWith21();
    }

    @Test
    void noContractFailsWith21InsteadOfCompleting() throws Exception {
        this.run(this.box("[]"));

        this.assertFailedWith21();
    }

    @Test
    void aPaymentWithoutAUsableChestFailsWith15AndRunsTheFailedStack() throws Exception {
        // It used to tell the player (15) but never raised Transaction Failed, so the room's failure stack stayed
        // quiet.
        this.run(this.box("[7]"));

        assertEquals(1, this.events.size());
        assertEquals(WiredEvent.Type.TRANSACTION_FAIL, this.events.getFirst().getType());
        assertEquals(
                ChestTransactionFailures.NO_OR_LOCKED_CHESTS,
                this.events.getFirst().getTransactionFailureReason());

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.user.getClient()).sendResponse(sent.capture());
        assertEquals(
                ChestTransactionFailures.NO_OR_LOCKED_CHESTS,
                ((WiredTransactionFailComposer) sent.getValue()).getReason());
    }

    /** An unlocked wired chest of someone else than the owner of the box, who is player 1. */
    private WiredTradingManager tradingOn(int chestId) {
        InteractionWiredChestCurrency chest =
                new InteractionWiredChestCurrency(chestId, 2, mock(polaris.hotel.items.Item.class), "", 0, 0);
        chest.getContents().enableWired();
        chest.getContents().setLocked(false);
        when(this.room.getUserItem(chestId)).thenReturn(chest);

        WiredTradingManager trading = mock(WiredTradingManager.class);
        RoomWiredRuntime runtime = mock(RoomWiredRuntime.class);
        when(runtime.getTradingManager()).thenReturn(trading);
        when(this.room.getWiredRuntime()).thenReturn(runtime);
        return trading;
    }

    @Test
    void aPlayerWhoIsTradingAlreadyRunsTheFailedStackWithReason4() throws Exception {
        WiredTradingManager trading = this.tradingOn(40);
        when(trading.getSession(this.user)).thenReturn(mock(WiredTradingSession.class));

        this.run(this.box("[7,40]"));

        assertEquals(1, this.events.size());
        assertEquals(
                ChestTransactionFailures.ALREADY_TRADING, this.events.getFirst().getTransactionFailureReason());
    }

    @Test
    void theHotelCanKeepTheBoxToTheChestsOfItsOwner() throws Exception {
        WiredTradingManager trading = this.tradingOn(40);
        WiredEffectInitTransaction box = this.box("[7,40]");
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getBoolean(ChestPolicy.OWN_CHESTS_ONLY, false)).thenReturn(true);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class, CALLS_REAL_METHODS)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            this.run(box);
        }
        verify(trading, never()).open(any(), any(), any(), anyInt(), any(), any(), anyInt(), any(), any());
        assertEquals(
                ChestTransactionFailures.NO_OR_LOCKED_CHESTS,
                this.events.getFirst().getTransactionFailureReason());

        this.run(box);
        verify(trading).open(any(), any(), any(), anyInt(), any(), any(), anyInt(), any(), any());
    }

    @Test
    void reason21IsASetupErrorForTheMonitor() {
        assertEquals(21, ChestTransactionFailures.MISCONFIG_TOO_MANY_OR_NO_CONTRACTS);
        assertTrue(ChestTransactionFailures.countsOnMonitor(21));
        assertEquals(ChestTransactionFailures.NONE, WiredEffectInitTransaction.contractCountRefusal(1));
        assertEquals(21, WiredEffectInitTransaction.contractCountRefusal(0));
        assertEquals(21, WiredEffectInitTransaction.contractCountRefusal(2));
    }
}
