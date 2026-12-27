package polaris.hotel.items.interactions.wired.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract.Term;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserInventory;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.inventory.ItemsComponent;
import polaris.hotel.wired.core.WiredManager;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeCancelledComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeCompletedComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeErrorComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeItemsComposer;
import polaris.messages.outgoing.rooms.items.WiredTradeOpenComposer;
import polaris.messages.outgoing.rooms.items.WiredTransactionFailComposer;
import polaris.messages.outgoing.rooms.items.WiredTransactionSuccessComposer;

/**
 * The AIR wired trade: the only way into a chest. Credit furni become a coin chest's coins, furni go
 * into a furni chest as themselves, a contract's payment lands in its chests and its reward comes out
 * of them -- and when anything cannot be met, everything on the table goes back.
 */
class WiredTradingManagerAirTest {
    private static final int PLAYER = 3;
    private static final int OWNER = 2;
    private static final int TROPHY = 900;
    private static final long LATER = 10_000L;

    private InMemoryChestStore store;
    private ChestStore previous;
    private MockedStatic<WiredManager> wired;
    private Room room;
    private User user;
    private GameClient client;
    private final Map<Integer, UserItem> inventory = new HashMap<>();

    @BeforeEach
    void setUp() {
        this.store = new InMemoryChestStore();
        this.previous = ChestStores.use(this.store);
        this.wired = mockStatic(WiredManager.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        this.wired.when(() -> WiredManager.dispatchEffectTriggeredEvent(any())).thenReturn(true);
        this.room = mock(Room.class);
        this.user = this.player();
    }

    @AfterEach
    void tearDown() {
        this.wired.close();
        ChestStores.use(this.previous);
    }

    private User player() {
        User player = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(PLAYER);
        when(info.getUsername()).thenReturn("Player");
        when(player.getUserInfo()).thenReturn(info);
        this.client = mock(GameClient.class);
        when(player.getClient()).thenReturn(this.client);

        UserInventory userInventory = mock(UserInventory.class);
        ItemsComponent items = mock(ItemsComponent.class);
        when(player.getInventory()).thenReturn(userInventory);
        when(userInventory.getItemsComponent()).thenReturn(items);
        when(items.getUserItem(anyInt())).thenAnswer(call -> this.inventory.get(call.<Integer>getArgument(0)));
        when(items.takeUserItemsAtomically(anyCollection())).thenAnswer(call -> {
            Collection<UserItem> taken = call.getArgument(0);
            taken.forEach(item -> this.inventory.remove(item.getId()));
            return true;
        });
        doAnswer(call -> {
                    UserItem item = call.getArgument(0);
                    this.inventory.put(item.getId(), item);
                    return null;
                })
                .when(items)
                .addItem(any(UserItem.class));
        return player;
    }

    private UserItem give(int id, String name, int baseId) {
        Item base = mock(Item.class);
        when(base.getName()).thenReturn(name);
        when(base.getId()).thenReturn(baseId);
        when(base.allowTrade()).thenReturn(true);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        UserItem item = mock(UserItem.class);
        when(item.getId()).thenReturn(id);
        when(item.getBaseItem()).thenReturn(base);
        when(item.getExtradata()).thenReturn("0");
        this.inventory.put(id, item);
        this.store.giveInventoryItem(id, PLAYER, baseId);
        return item;
    }

    private static Item chestFurni() {
        Item base = mock(Item.class);
        ItemInteraction interaction = mock(ItemInteraction.class);
        doReturn(InteractionWiredChestFurni.class).when(interaction).getType();
        when(base.getInteractionType()).thenReturn(interaction);
        return base;
    }

    private static <T extends InteractionWiredChest> T wiredChest(T chest) {
        chest.getContents().enableWired();
        chest.getContents().setLocked(false);
        return chest;
    }

    private List<MessageComposer> sent() {
        ArgumentCaptor<MessageComposer> captor = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.client, atLeastOnce()).sendResponse(captor.capture());
        return captor.getAllValues();
    }

    private <T> List<T> sent(Class<T> type) {
        List<T> matches = new ArrayList<>();
        for (MessageComposer composer : this.sent()) {
            if (type.isInstance(composer)) matches.add(type.cast(composer));
        }
        return matches;
    }

    private static int failureId(WiredTradeCancelledComposer composer) {
        try {
            java.lang.reflect.Field field = WiredTradeCancelledComposer.class.getDeclaredField("failureId");
            field.setAccessible(true);
            return field.getInt(composer);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private boolean acceptAndConfirm(WiredTradingManager manager) {
        WiredTradingSession session = manager.getSession(this.user);
        assertTrue(session.accept(0L), "the offer can be accepted");
        return manager.settle(this.user, LATER);
    }

    @Test
    void aCoinChestDepositRedeemsCreditFurniIntoCoins() {
        InteractionWiredChestCurrency chest = new InteractionWiredChestCurrency(10, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(101, "CF_50", 1);
        give(102, "CF_100", 2);
        give(103, "chair", 3);

        assertNotNull(manager.openDeposit(this.user, chest, 300));
        assertEquals(2, manager.offer(this.user, List.of(101, 102, 103), false));
        assertEquals(
                WiredTradeErrorComposer.INVALID_ITEM,
                this.sent(WiredTradeErrorComposer.class).getFirst().getErrorId(),
                "a chair is no coin");

        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(150, chest.getContents().getCoins());
        assertEquals(150, this.store.chests.get(10).coins());
        assertEquals(1, this.store.inventoryCount(PLAYER), "only the chair is left");
        assertTrue(this.inventory.containsKey(103), "the refused chair went back");
        assertEquals(1, this.sent(WiredTradeCompletedComposer.class).size());
        assertEquals(
                WiredTransactionSuccessComposer.TYPE_DEPOSIT,
                this.sent(WiredTransactionSuccessComposer.class).getFirst().getType());
    }

    @Test
    void aFurniChestDepositMovesTheItemsThemselves() {
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(201, "chair", 3);
        give(202, "lamp", 4);

        manager.openDeposit(this.user, chest, 300);
        manager.offer(this.user, List.of(201, 202), false);
        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(2, chest.getContents().furniItemCount());
        assertEquals(2, this.store.storedCount(20));
        assertEquals(0, this.store.inventoryCount(PLAYER));
        assertTrue(this.store.stored.containsKey(201), "the item keeps its id in the chest");
    }

    @Test
    void aTradeLockGivenWhileTheWindowIsOpenRefusesTheConfirm() {
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(201, "chair", 3);

        manager.openDeposit(this.user, chest, 300);
        manager.offer(this.user, List.of(201), false);

        polaris.hotel.users.UserStats stats = mock(polaris.hotel.users.UserStats.class);
        when(this.user.getUserStats()).thenReturn(stats);

        assertFalse(this.acceptAndConfirm(manager));

        assertEquals(0, chest.getContents().furniItemCount());
        assertTrue(this.inventory.containsKey(201), "the chair went back");
        assertEquals(
                ChestTransactionFailures.USER_CANT_TRADE,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
        assertNull(manager.getSession(this.user));
    }

    @Test
    void walkingAwayHandsEverythingBack() {
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(201, "chair", 3);

        manager.openDeposit(this.user, chest, 300);
        manager.offer(this.user, List.of(201), false);
        manager.cancel(this.user, WiredTradingSession.FAILURE_SILENT);

        assertTrue(this.inventory.containsKey(201));
        assertEquals(0, chest.getContents().furniItemCount());
        assertNull(manager.getSession(this.user));
    }

    @Test
    void theTableTakesNineKindsOfFurniAndAnyNumberOfEach() {
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        List<Integer> kinds = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            UserItem item = give(400 + i, "chair" + i, 40 + i);
            when(item.getBaseItem().allowInventoryStack()).thenReturn(true);
            kinds.add(400 + i);
        }
        List<Integer> chairs = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            UserItem item = give(450 + i, "chair0", 40);
            when(item.getBaseItem().allowInventoryStack()).thenReturn(true);
            chairs.add(450 + i);
        }

        manager.openDeposit(this.user, chest, 300);
        assertEquals(9, manager.offer(this.user, kinds, false), "AIR's offer grid has nine slots");
        assertEquals(
                WiredTradeErrorComposer.TOO_MANY_DIFFERENT_ITEMS,
                this.sent(WiredTradeErrorComposer.class).getFirst().getErrorId());
        assertTrue(this.inventory.containsKey(409), "the tenth kind stays in the inventory");

        assertEquals(12, manager.offer(this.user, chairs, false), "more of a kind already on the table fits");
        assertTrue(this.acceptAndConfirm(manager));
        assertEquals(21, chest.getContents().furniItemCount());
    }

    private ContractRules thirtyCoinsForTrophies(int trophies) {
        return ContractRules.of(
                List.of(List.of(Term.currency(InteractionWiredContract.DIR_PAY, -1, 30))),
                List.of(Term.furni(InteractionWiredContract.DIR_RECEIVE, false, TROPHY, "", trophies)));
    }

    private InteractionWiredChestFurni trophyChest(int trophies) {
        InteractionWiredChestFurni chest =
                wiredChest(new InteractionWiredChestFurni(40, OWNER, chestFurni(), "", 0, 0));
        Item base = mock(Item.class);
        when(base.allowTrade()).thenReturn(true);
        when(base.getId()).thenReturn(TROPHY);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        List<UserItem> stock = new ArrayList<>();
        for (int i = 0; i < trophies; i++) {
            UserItem item = mock(UserItem.class);
            when(item.getId()).thenReturn(500 + i);
            when(item.getBaseItem()).thenReturn(base);
            this.store.giveInventoryItem(500 + i, OWNER, TROPHY);
            stock.add(item);
        }
        assertEquals(trophies, chest.depositFurni(OWNER, stock).size());
        return chest;
    }

    @Test
    void aContractTradePaysIntoTheChestsAndRewardsOutOfThem() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_10", 1);
        give(302, "CF_20", 2);

        assertNotNull(manager.open(
                this.user, this.thirtyCoinsForTrophies(1), 1, "Well done", "generic", 60, List.of(coins, trophies)));
        manager.offer(this.user, List.of(301, 302), false);
        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(30, coins.getContents().getCoins(), "the credit furni became the coin chest's coins");
        assertEquals(1, trophies.getContents().furniItemCount());
        assertEquals(1, this.store.inventoryCount(PLAYER), "the trophy is the player's now");
        List<WiredTransactionSuccessComposer> successes = this.sent(WiredTransactionSuccessComposer.class);
        assertEquals(1, successes.size(), "one message for one trade");
        assertEquals(
                WiredTransactionSuccessComposer.TYPE_TRADE, successes.getFirst().getType());
    }

    @Test
    void aRewardTheChestsCannotPayRefusesAndReturnsThePayment() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_30", 1);

        manager.open(this.user, this.thirtyCoinsForTrophies(5), 1, "", "generic", 60, List.of(coins, trophies));
        manager.offer(this.user, List.of(301), false);
        assertFalse(this.acceptAndConfirm(manager));

        assertEquals(0, coins.getContents().getCoins());
        assertEquals(2, trophies.getContents().furniItemCount());
        assertTrue(this.inventory.containsKey(301), "the credit furni went back");
        assertEquals(1, this.store.inventoryCount(PLAYER));
        assertEquals(1, this.sent(WiredTradeCancelledComposer.class).size());
    }

    @Test
    void aChestPickedUpWhileADepositWindowIsOpenTakesNothingAndHandsTheOfferBack() {
        when(this.room.getId()).thenReturn(5);
        InteractionWiredChestCurrency chest = new InteractionWiredChestCurrency(10, OWNER, chestFurni(), "", 0, 0);
        chest.setRoomId(5);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(101, "CF_50", 1);

        assertNotNull(manager.openDeposit(this.user, chest, 300));
        manager.offer(this.user, List.of(101), false);
        // The owner picks the chest up: it is in an inventory now, not in this room.
        chest.setRoomId(0);

        assertFalse(this.acceptAndConfirm(manager));

        assertEquals(0, chest.getContents().getCoins());
        assertTrue(this.inventory.containsKey(101), "the credit furni went back");
    }

    @Test
    void aNegotiationEndedWhileItSettlesPaysNoRewardForWhatItHandedBack() {
        InteractionWiredChestFurni trophies = org.mockito.Mockito.spy(this.trophyChest(2));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "chair", 7);
        ContractRules swap = ContractRules.of(
                List.of(List.of(Term.furni(InteractionWiredContract.DIR_PAY, false, 7, "", 1))),
                List.of(Term.furni(InteractionWiredContract.DIR_RECEIVE, false, TROPHY, "", 1)));

        assertNotNull(manager.open(this.user, swap, 1, "", "generic", 60, List.of(trophies)));
        manager.offer(this.user, List.of(301), false);
        assertTrue(manager.getSession(this.user).canAccept(), this.tradeErrors().toString());
        assertTrue(manager.getSession(this.user).accept(0L));

        // A timeout, a cancel or the player leaving lands once the confirmation has passed and the chests are read:
        // the session closes and the furni on the table go back to the inventory.
        boolean[] ended = {false};
        doAnswer(call -> {
                    if (!ended[0]) {
                        ended[0] = true;
                        manager.cancel(this.user, WiredTradingSession.FAILURE_TIMEOUT);
                    }
                    return call.callRealMethod();
                })
                .when(trophies)
                .chestKind();

        assertFalse(manager.settle(this.user, LATER));

        assertEquals(2, trophies.getContents().furniItemCount(), "no reward left the chest");
        assertTrue(this.inventory.containsKey(301), "the furni that was handed back is still the player's");
        assertEquals(1, this.store.inventoryCount(PLAYER), "and nothing was added on top of it");
    }

    @Test
    void aTradeOpenedWhileThePreviousOneSettlesWaitsWithoutBlockingTheRoomsTrades() throws Exception {
        InteractionWiredChestFurni trophies = org.mockito.Mockito.spy(this.trophyChest(2));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "chair", 7);
        ContractRules swap = ContractRules.of(
                List.of(List.of(Term.furni(InteractionWiredContract.DIR_PAY, false, 7, "", 1))),
                List.of(Term.furni(InteractionWiredContract.DIR_RECEIVE, false, TROPHY, "", 1)));

        assertNotNull(manager.open(this.user, swap, 1, "", "generic", 0, List.of(trophies)));
        manager.offer(this.user, List.of(301), false);
        WiredTradingSession settling = manager.getSession(this.user);
        assertTrue(settling.accept(0L));

        // While the settlement reads the chests, wired opens another trade for the same player on another thread. It
        // waits for the settlement, and must not hold what the settlement needs to finish.
        InteractionWiredChestFurni others = this.trophyChest(1);
        Thread opener = new Thread(() -> manager.open(this.user, swap, 1, "", "generic", 0, List.of(others)));
        opener.setDaemon(true);
        Thread settler = Thread.currentThread();
        boolean[] started = {false};
        doAnswer(call -> {
                    if (Thread.currentThread() == settler && !started[0]) {
                        started[0] = true;
                        opener.start();
                        long giveUp = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
                        while (opener.getState() != Thread.State.BLOCKED && System.nanoTime() < giveUp) Thread.sleep(5);
                        assertEquals(Thread.State.BLOCKED, opener.getState(), "the new trade waits");

                        Thread reader = new Thread(() -> manager.awaitsReplacement(this.user));
                        reader.setDaemon(true);
                        reader.start();
                        reader.join(2_000);
                        assertFalse(reader.isAlive(), "the manager is free while the new trade waits");
                    }
                    return call.callRealMethod();
                })
                .when(trophies)
                .chestKind();

        assertTrue(manager.settle(this.user, LATER));
        opener.join(5_000);

        assertFalse(opener.isAlive());
        assertFalse(this.inventory.containsKey(301), "the first trade was paid");
        assertNotNull(manager.getSession(this.user), "the new trade is still open");
        assertTrue(manager.getSession(this.user) != settling);
    }

    private static Object field(Object composer, String name) {
        try {
            java.lang.reflect.Field field = composer.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(composer);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private List<Integer> tradeErrors() {
        return this.sent(WiredTradeErrorComposer.class).stream()
                .map(WiredTradeErrorComposer::getErrorId)
                .toList();
    }

    /** The last table state the player got. */
    private WiredTradeItemsComposer lastState(WiredTradingManager manager) {
        WiredTradingSession session = manager.getSession(this.user);
        manager.pushState(this.user, session);
        List<WiredTradeItemsComposer> states = this.sent(WiredTradeItemsComposer.class);
        return states.getLast();
    }

    /** Whether the last table state says the requirements are met (AIR's met boolean). */
    private boolean met(WiredTradingManager manager) {
        return (boolean) field(this.lastState(manager), "canAccept");
    }

    /** The last table state's count (AIR "extra": met N times). */
    private int extra(WiredTradingManager manager) {
        return (int) field(this.lastState(manager), "extra");
    }

    @Test
    void aCreditFurniWorthMoreThanThePriceIsRefusedWithTradeError5() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "CF_10", 2);
        give(303, "CF_10", 2);
        give(304, "CF_10", 2);
        give(305, "CF_10", 2);

        manager.open(this.user, this.thirtyCoinsForTrophies(1), 1, "", "generic", 0, List.of(coins, trophies));
        assertEquals(0, manager.offer(this.user, List.of(301), false), "fifty coins exceed thirty");
        assertEquals(List.of(WiredTradeErrorComposer.EXCEEDS_REQUIREMENTS), this.tradeErrors());
        assertTrue(this.inventory.containsKey(301), "the refused credit furni never left the inventory");

        assertEquals(2, manager.offer(this.user, List.of(302, 303), false));
        assertFalse(this.met(manager), "twenty of thirty is not met");
        assertEquals(1, manager.offer(this.user, List.of(304), false));
        assertTrue(this.met(manager), "thirty of thirty is met");
        assertEquals(1, this.extra(manager));

        // Anything more: the requirements are already met (error 4).
        assertEquals(0, manager.offer(this.user, List.of(305), false));
        assertEquals(WiredTradeErrorComposer.ALREADY_MET, this.tradeErrors().get(1));

        assertTrue(this.acceptAndConfirm(manager));
        assertEquals(30, coins.getContents().getCoins(), "exactly the price, never the fifty");
        assertTrue(this.inventory.containsKey(301));
        assertTrue(this.inventory.containsKey(305));
    }

    @Test
    void aBatchKeepsWhatFitsAndRefusesTheRest() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "CF_10", 2);
        give(303, "CF_10", 2);
        give(304, "CF_10", 2);

        manager.open(this.user, this.thirtyCoinsForTrophies(1), 1, "", "generic", 0, List.of(coins, trophies));
        assertEquals(3, manager.offer(this.user, List.of(301, 302, 303, 304), false));
        assertEquals(List.of(WiredTradeErrorComposer.EXCEEDS_REQUIREMENTS), this.tradeErrors());
        assertTrue(this.acceptAndConfirm(manager));
        assertEquals(30, coins.getContents().getCoins());
        assertTrue(this.inventory.containsKey(301));
    }

    @Test
    void furniPastWhatTheContractAsksIsRefused() {
        InteractionWiredChestFurni chairs =
                wiredChest(new InteractionWiredChestFurni(41, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "chair", 7);
        give(302, "chair", 7);
        give(303, "chair", 7);
        give(304, "table", 8);
        ContractRules twoChairs = ContractRules.of(
                List.of(List.of(Term.furni(InteractionWiredContract.DIR_PAY, false, 7, "", 2))), List.of());

        manager.open(this.user, twoChairs, 2, "", "generic", 0, List.of(chairs));
        assertEquals(0, manager.offer(this.user, List.of(304), false), "the contract asks for no table");
        assertEquals(2, manager.offer(this.user, List.of(301, 302), false));
        assertEquals(0, manager.offer(this.user, List.of(303), false), "a third chair: already met");
        assertEquals(
                List.of(WiredTradeErrorComposer.EXCEEDS_REQUIREMENTS, WiredTradeErrorComposer.ALREADY_MET),
                this.tradeErrors());
        assertTrue(this.acceptAndConfirm(manager));
        assertEquals(2, chairs.getContents().furniItemCount());
    }

    @Test
    void theAutoMultiplierIsMetOnlyOnAWholeNumberOfRuns() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(3);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "CF_10", 2);
        give(303, "CF_10", 2);

        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                new ContractMultiplier(ContractMultiplier.MODE_AUTO, 2),
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of());
        // Fifty coins fit under the limit (sixty) but lie between one and two runs: not met, nothing to settle.
        assertEquals(1, manager.offer(this.user, List.of(301), false));
        assertFalse(this.met(manager));
        assertEquals(0, this.extra(manager));
        assertFalse(manager.getSession(this.user).accept(0L));

        // Sixty: two runs, met (2x); another ten would pass the limit.
        assertEquals(1, manager.offer(this.user, List.of(302), false));
        assertTrue(this.met(manager));
        assertEquals(2, this.extra(manager));
        assertEquals(0, manager.offer(this.user, List.of(303), false));
        assertEquals(List.of(WiredTradeErrorComposer.ALREADY_MET), this.tradeErrors());

        assertTrue(this.acceptAndConfirm(manager));
        assertEquals(60, coins.getContents().getCoins());
        assertEquals(1, trophies.getContents().furniItemCount(), "two trophies for two runs");
    }

    @Test
    void theFixedMultiplierCountsTheRunsCoveredAndIsMetOnlyAtAllOfThem() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(3);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_30", 1);
        give(302, "CF_50", 2);
        give(303, "CF_30", 1);

        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                new ContractMultiplier(ContractMultiplier.MODE_FIXED, 2),
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of());
        assertEquals(1, manager.offer(this.user, List.of(301), false));
        assertFalse(this.met(manager));
        assertEquals(1, this.extra(manager), "met 1/2");
        assertEquals(0, manager.offer(this.user, List.of(302), false), "eighty coins exceed sixty");
        assertEquals(List.of(WiredTradeErrorComposer.EXCEEDS_REQUIREMENTS), this.tradeErrors());
        assertEquals(1, manager.offer(this.user, List.of(303), false));
        assertTrue(this.met(manager));
        assertEquals(2, this.extra(manager), "met 2/2");
    }

    @Test
    void aChestDepositStillTakesAnyAmount() {
        InteractionWiredChestCurrency chest =
                wiredChest(new InteractionWiredChestCurrency(31, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "CF_100", 2);

        manager.openDeposit(this.user, chest, 300);
        assertEquals(2, manager.offer(this.user, List.of(301, 302), false));
        assertTrue(this.acceptAndConfirm(manager));
        assertEquals(150, chest.getContents().getCoins());
    }

    @Test
    void aContractWithoutAUsableChestDoesNotOpen() {
        InteractionWiredChestCurrency locked = new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0);
        locked.getContents().enableWired();
        WiredTradingManager manager = new WiredTradingManager(this.room);

        assertNull(manager.open(this.user, this.thirtyCoinsForTrophies(1), 1, "", "generic", 60, List.of(locked)));
        assertNull(manager.getSession(this.user));
        assertEquals(
                ChestTransactionFailures.NO_OR_LOCKED_CHESTS,
                this.sent(WiredTransactionFailComposer.class).getFirst().getReason());
    }

    private UserItem givePoster(int id, String posterId) {
        UserItem item = give(id, "poster", 4001);
        when(item.getBaseItem().getType()).thenReturn(FurnitureType.WALL);
        when(item.getExtradata()).thenReturn(posterId);
        return item;
    }

    @Test
    void aPosterPaymentIsPaidOnlyByThatPoster() {
        InteractionWiredChestFurni chest =
                wiredChest(new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        givePoster(601, "7");
        givePoster(602, "501");
        ContractRules rules = ContractRules.of(
                List.of(List.of(Term.furni(InteractionWiredContract.DIR_PAY, true, 4001, "501", 1))), List.of());

        assertNotNull(manager.open(this.user, rules, 1, "", "generic", 60, List.of(chest)));
        manager.offer(this.user, List.of(601), false);
        assertFalse(manager.getSession(this.user).canAccept(), "poster 7 is not poster 501");

        manager.offer(this.user, List.of(602), false);
        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(1, chest.getContents().furniItemCount());
        assertEquals("501", chest.getContents().furniItems().getFirst().legacyPosterId);
        assertTrue(this.inventory.containsKey(601), "the other poster went back");
    }

    @Test
    void notEnoughCoinsOnTheTableCannotBeAccepted() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_10", 1);

        manager.open(this.user, this.thirtyCoinsForTrophies(1), 1, "", "generic", 60, List.of(coins, trophies));
        manager.offer(this.user, List.of(301), false);

        assertFalse(manager.getSession(this.user).accept(0L));
        assertEquals(1, trophies.getContents().furniItemCount());
    }

    @Test
    void aDonationTakesEverythingOfferedAndCountsAsAPayment() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni furni =
                wiredChest(new InteractionWiredChestFurni(40, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "chair", 3);

        assertNotNull(manager.openDonation(this.user, "A thank you", "games", 60, List.of(coins, furni)));
        assertEquals(2, manager.offer(this.user, List.of(301, 302), false));
        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(50, coins.getContents().getCoins());
        assertEquals(1, furni.getContents().furniItemCount());
        assertEquals(0, this.store.inventoryCount(PLAYER));
        assertEquals(
                WiredTransactionSuccessComposer.TYPE_PAYMENT,
                this.sent(WiredTransactionSuccessComposer.class).getFirst().getType());
        assertEquals(
                new polaris.hotel.wired.core.WiredEvent.TransactionTotals(1, 1, 50, 0, 0),
                this.lastEvent().getTransactionTotals(),
                "a donation runs once: a chair and 50 coins in, nothing out");
    }

    @Test
    void aFixedMultiplierPaysAndRewardsTheContractThatManyTimes() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(3);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "CF_10", 2);

        assertNotNull(manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                new ContractMultiplier(ContractMultiplier.MODE_FIXED, 2),
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of(77)));
        manager.offer(this.user, List.of(301, 302), false);
        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(60, coins.getContents().getCoins(), "sixty coins paid for two runs");
        assertEquals(1, trophies.getContents().furniItemCount(), "two trophies handed out");
        assertEquals(2, this.store.inventoryCount(PLAYER));

        // AIR @event.transaction_complete.*: two runs, 60 coins in, two trophies out.
        polaris.hotel.wired.core.WiredEvent completed = this.lastEvent();
        assertEquals(polaris.hotel.wired.core.WiredEvent.Type.TRANSACTION_COMPLETE, completed.getType());
        assertEquals(
                new polaris.hotel.wired.core.WiredEvent.TransactionTotals(2, 0, 60, 2, 0),
                completed.getTransactionTotals());
    }

    private polaris.hotel.wired.core.WiredEvent lastEvent() {
        ArgumentCaptor<polaris.hotel.wired.core.WiredEvent> events =
                ArgumentCaptor.forClass(polaris.hotel.wired.core.WiredEvent.class);
        this.wired.verify(() -> WiredManager.dispatchEffectTriggeredEvent(events.capture()), atLeastOnce());
        return events.getAllValues().get(events.getAllValues().size() - 1);
    }

    @Test
    void anOpenNegotiationIsReadAsTheUsersTransaction() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_10", 1);
        give(302, "CF_10", 2);
        give(303, "CF_10", 3);

        assertEquals(0, manager.contractId(this.user), "no negotiation");
        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of(77, 78));
        WiredTradingSession session = manager.getSession(this.user);

        assertEquals(77, manager.contractId(this.user), "the first contract it started from");
        assertFalse(session.canAccept());
        manager.offer(this.user, List.of(301, 302, 303), false);
        assertTrue(session.canAccept());
        assertEquals(1, session.timesToSettle());
        assertEquals(WiredTradingSession.STATE_ADDING_ITEMS, session.getState());
    }

    @Test
    void aMultipliedRewardTheChestsCannotCoverPaysNothing() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_90", 1);

        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                new ContractMultiplier(ContractMultiplier.MODE_FIXED, 3),
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of());
        manager.offer(this.user, List.of(301), false);
        assertFalse(this.acceptAndConfirm(manager), "three trophies asked, two in the chest");

        assertEquals(0, coins.getContents().getCoins());
        assertEquals(2, trophies.getContents().furniItemCount());
        assertTrue(this.inventory.containsKey(301), "the payment went back");
    }

    @Test
    void theAutoMultiplierRunsAsOftenAsTheOfferPays() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(5);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);
        give(302, "CF_40", 2);

        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                new ContractMultiplier(ContractMultiplier.MODE_AUTO, 10),
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of());
        manager.offer(this.user, List.of(301, 302), false);
        assertEquals(3, manager.getSession(this.user).timesMet(), "ninety coins pay thirty three times");
        assertTrue(this.acceptAndConfirm(manager));

        assertEquals(90, coins.getContents().getCoins(), "both credit furni were needed for ninety coins");
        assertEquals(2, trophies.getContents().furniItemCount(), "three trophies handed out");
    }

    @Test
    void cancellingASpecificContractLeavesOtherNegotiationsAlone() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);

        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of(77));
        manager.offer(this.user, List.of(301), false);

        assertFalse(manager.cancelRunning(this.user, List.of(78)), "another contract's cancel");
        assertNotNull(manager.getSession(this.user));
        assertTrue(manager.cancelRunning(this.user, List.of(77)));
        assertNull(manager.getSession(this.user));
        assertTrue(this.inventory.containsKey(301), "the offer went back");
        assertEquals(
                ChestTransactionFailures.TRADE_CANCELLED,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
    }

    @Test
    void cancellingAnyEndsAContractButNotAPlainDeposit() {
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);

        manager.openDeposit(this.user, chest, 300);
        assertFalse(manager.cancelRunning(this.user, null), "the player's own deposit stays open");
        manager.cancel(this.user, WiredTradingSession.FAILURE_SILENT);

        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        manager.openDonation(this.user, "", "generic", 0, List.of(coins), List.of(5));
        assertTrue(manager.cancelRunning(this.user, null));
        assertNull(manager.getSession(this.user));
    }

    @Test
    void leavingTheRoomEndsANegotiationWithoutATimeoutAndHandsTheOfferBack() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_10", 1);

        // Timeout off (0): before, nothing ended this negotiation until the room unloaded.
        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of(5));
        manager.offer(this.user, List.of(301), false);
        assertFalse(this.inventory.containsKey(301), "on the table");

        manager.leftRoom(this.user);

        assertNull(manager.getSession(this.user));
        assertTrue(this.inventory.containsKey(301), "the credit furni went back");
        assertEquals(
                ChestTransactionFailures.TRADE_CANCELLED,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
        ArgumentCaptor<polaris.hotel.wired.core.WiredEvent> events =
                ArgumentCaptor.forClass(polaris.hotel.wired.core.WiredEvent.class);
        this.wired.verify(() -> WiredManager.dispatchEffectTriggeredEvent(events.capture()), atLeastOnce());
        polaris.hotel.wired.core.WiredEvent failed =
                events.getAllValues().get(events.getAllValues().size() - 1);
        assertEquals(polaris.hotel.wired.core.WiredEvent.Type.TRANSACTION_FAIL, failed.getType());
        assertEquals(ChestTransactionFailures.TRADE_CANCELLED, failed.getTransactionFailureReason());

        manager.openDeposit(this.user, trophies, 300);
        manager.leftRoom(this.user);
        assertNull(manager.getSession(this.user), "a plain deposit ends too");
    }

    @Test
    void aLapsedNegotiationEndsWithTheTimeoutReason() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);

        WiredTradingSession session = manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                30,
                List.of(coins, trophies),
                List.of());
        long opened = System.currentTimeMillis();

        assertFalse(manager.expire(this.user, session, opened + 10_000L), "still open after ten seconds");
        assertTrue(manager.expire(this.user, session, opened + 31_000L));
        assertNull(manager.getSession(this.user));
        assertEquals(
                ChestTransactionFailures.TIMEOUT,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
        assertFalse(manager.expire(this.user, session, opened + 60_000L), "only once");
    }

    @Test
    void anEmptyDonationIsRefused() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);

        manager.openDonation(this.user, "", "generic", 60, List.of(coins));

        assertFalse(this.acceptAndConfirm(manager));
        assertEquals(0, coins.getContents().getCoins());
        assertEquals(1, this.sent(WiredTradeCancelledComposer.class).size());
    }

    private static boolean overridesPrevious(WiredTradeOpenComposer composer) {
        try {
            java.lang.reflect.Field field = WiredTradeOpenComposer.class.getDeclaredField("overridePreviousTrade");
            field.setAccessible(true);
            return field.getBoolean(composer);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private WiredTradingSession openTrophyTrade(WiredTradingManager manager, InteractionWiredChest... chests) {
        return manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                0,
                List.of(chests),
                List.of(77));
    }

    private List<Integer> transactionFailures() {
        return this.sent(polaris.messages.outgoing.rooms.items.WiredTransactionFailComposer.class).stream()
                .map(composer -> (int) field(composer, "reason"))
                .toList();
    }

    @Test
    void aPlayerWhoIsTradingAlreadyKeepsThatTradeAndHearsWhy() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_30", 1);

        WiredTradingSession first = this.openTrophyTrade(manager, coins, trophies);
        manager.offer(this.user, List.of(301), false);

        assertNull(this.openTrophyTrade(manager, coins, trophies));
        assertNull(manager.openDonation(this.user, "", "generic", 60, List.of(coins)));

        assertEquals(first, manager.getSession(this.user));
        assertEquals(1, this.sent(WiredTradeOpenComposer.class).size(), "the open window is left alone");
        assertEquals(
                List.of(ChestTransactionFailures.ALREADY_TRADING, ChestTransactionFailures.ALREADY_TRADING),
                this.transactionFailures());
        assertFalse(this.inventory.containsKey(301), "the offer stays on the table");
    }

    @Test
    void anotherDepositReplacesThePlayersOwnDeposit() {
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);

        WiredTradingSession first = manager.openDeposit(this.user, chest, 300);
        WiredTradingSession second = manager.openDeposit(this.user, chest, 300);

        assertNotNull(second);
        assertTrue(first != second);
        assertTrue(overridesPrevious(this.sent(WiredTradeOpenComposer.class).getLast()));
    }

    @Test
    void aContractShowsWhatItAsksAtOnceAndADepositDoesNot() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);

        this.openTrophyTrade(manager, coins, this.trophyChest(1));
        manager.cancel(this.user, WiredTradingSession.FAILURE_SILENT);
        manager.openDeposit(this.user, coins, 300);

        List<WiredTradeOpenComposer> opened = this.sent(WiredTradeOpenComposer.class);
        assertEquals(true, field(opened.getFirst(), "showRequirementsImmediate"));
        assertEquals(false, field(opened.getLast(), "showRequirementsImmediate"));
    }

    @Test
    void confirmingBeforeTheCountdownEndsSaysItWentTooFast() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_30", 1);

        this.openTrophyTrade(manager, coins, this.trophyChest(1));
        manager.offer(this.user, List.of(301), false);
        assertTrue(manager.getSession(this.user).accept(0L));
        assertFalse(manager.settle(this.user, 500L));

        assertEquals(
                ChestTransactionFailures.TOO_FAST,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
        assertTrue(this.inventory.containsKey(301), "the offer went back");
    }

    @Test
    void aChestOwnerWithATradeLockRefusesTheContractOnlyWhenTheHotelAsksForIt() {
        InteractionWiredChestCurrency coins = org.mockito.Mockito.spy(
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0)));
        User owner = mock(User.class);
        polaris.hotel.users.UserStats stats = mock(polaris.hotel.users.UserStats.class);
        when(owner.getUserStats()).thenReturn(stats);
        when(stats.allowTrade()).thenReturn(false);
        doReturn(owner).when(coins).owner();
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_30", 1);
        this.openTrophyTrade(manager, coins, trophies);
        manager.offer(this.user, List.of(301), false);

        polaris.core.ConfigurationManager configuration = mock(
                polaris.core.ConfigurationManager.class,
                call -> polaris.hotel.items.ChestPolicy.OWNER_TRADE_LOCK.equals(
                                call.getArguments().length > 0 ? call.getArgument(0) : null)
                        ? (Object) true
                        : org.mockito.Mockito.RETURNS_DEFAULTS.answer(call));
        try (MockedStatic<polaris.WiredPlatform> platform =
                mockStatic(polaris.WiredPlatform.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            platform.when(polaris.WiredPlatform::configuration).thenReturn(configuration);
            assertFalse(this.acceptAndConfirm(manager));
        }
        assertEquals(
                ChestTransactionFailures.CHEST_OWNER_CANT_TRADE,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
        assertTrue(this.inventory.containsKey(301), "the offer went back");

        this.openTrophyTrade(manager, coins, trophies);
        manager.offer(this.user, List.of(301), false);
        assertTrue(this.acceptAndConfirm(manager), "the setting is off by default");
    }

    @Test
    void anInitiateStackedOnACancelReplacesTheTradeInTheOpenWindow() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_50", 1);

        this.openTrophyTrade(manager, coins, trophies);
        manager.offer(this.user, List.of(301), false);

        assertTrue(manager.cancelForReplacement(this.user, List.of(77)));
        assertNull(manager.getSession(this.user));
        assertTrue(this.inventory.containsKey(301), "the offer went back");
        assertTrue(manager.awaitsReplacement(this.user));

        this.openTrophyTrade(manager, coins, trophies);

        assertTrue(this.sent(WiredTradeCancelledComposer.class).isEmpty(), "the window is never told to close");
        List<WiredTradeOpenComposer> opened = this.sent(WiredTradeOpenComposer.class);
        assertFalse(overridesPrevious(opened.getFirst()));
        assertTrue(overridesPrevious(opened.get(1)), "the new trade overrides the cancelled one in place");
        assertFalse(manager.awaitsReplacement(this.user));
        assertFalse(manager.flushReplacement(this.user), "nothing is left to tell");
        assertNotNull(manager.getSession(this.user));
    }

    @Test
    void aCancelWaitingForAReplacementThatNeverComesClosesTheWindow() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);

        this.openTrophyTrade(manager, coins, trophies);
        assertFalse(manager.cancelForReplacement(this.user, List.of(78)), "another contract's cancel");
        assertTrue(manager.cancelForReplacement(this.user, null));

        assertTrue(manager.flushReplacement(this.user));
        assertEquals(
                ChestTransactionFailures.TRADE_CANCELLED,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
        assertFalse(manager.flushReplacement(this.user), "only once");
    }

    private void verifyMonitorCount(String reason, int sourceId, int times) {
        this.wired.verify(
                () -> WiredManager.noteTransactionFailure(
                        org.mockito.ArgumentMatchers.eq(0),
                        org.mockito.ArgumentMatchers.contains(reason),
                        org.mockito.ArgumentMatchers.eq(WiredTradingManager.MONITOR_SOURCE),
                        org.mockito.ArgumentMatchers.eq(sourceId)),
                org.mockito.Mockito.times(times));
    }

    private void verifyNothingCountedOnTheMonitor() {
        this.wired.verify(
                () -> WiredManager.noteTransactionFailure(
                        anyInt(),
                        org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyString(),
                        anyInt()),
                org.mockito.Mockito.never());
    }

    @Test
    void aRewardTheChestsRanOutOfCountsAsATransactionFailureOnTheMonitor() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_90", 1);

        manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                new ContractMultiplier(ContractMultiplier.MODE_FIXED, 3),
                1,
                "",
                "generic",
                0,
                List.of(coins, trophies),
                List.of(77));
        manager.offer(this.user, List.of(301), false);
        assertFalse(this.acceptAndConfirm(manager));

        this.verifyMonitorCount("(" + ChestTransactionFailures.FUNDS_GONE + ")", 77, 1);
    }

    @Test
    void aContractWithoutAUsableChestCountsOnTheMonitor() {
        InteractionWiredChestCurrency locked = new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0);
        locked.getContents().enableWired();
        WiredTradingManager manager = new WiredTradingManager(this.room);

        assertNull(manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                0,
                List.of(locked),
                List.of(55)));

        this.verifyMonitorCount("no usable chest", 55, 1);
    }

    @Test
    void whatThePlayerDoesIsNotCountedOnTheMonitor() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);

        // Walking away, a lapsed offer, a Cancel Transaction box, an empty donation, a plain deposit.
        this.openTrophyTrade(manager, coins, trophies);
        manager.cancel(this.user, WiredTradingSession.FAILURE_SILENT);
        WiredTradingSession lapsing = manager.open(
                this.user,
                this.thirtyCoinsForTrophies(1),
                ContractMultiplier.NONE,
                1,
                "",
                "generic",
                30,
                List.of(coins, trophies),
                List.of(77));
        assertTrue(manager.expire(this.user, lapsing, System.currentTimeMillis() + 31_000L));
        this.openTrophyTrade(manager, coins, trophies);
        assertTrue(manager.cancelRunning(this.user, List.of(77)));
        manager.openDonation(this.user, "", "generic", 60, List.of(coins));
        assertFalse(this.acceptAndConfirm(manager));
        manager.openDeposit(this.user, new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0), 300);
        manager.cancel(this.user, WiredTradingSession.FAILURE_REWARD_UNAVAILABLE);

        this.verifyNothingCountedOnTheMonitor();
    }

    @Test
    void onlyTheRoomsAndTheServersFailuresCountOnTheMonitor() {
        for (int reason : List.of(
                ChestTransactionFailures.MISCONFIGURED,
                ChestTransactionFailures.FUNDS_GONE,
                ChestTransactionFailures.CHEST_FULL,
                ChestTransactionFailures.NOT_A_WIRED_CHEST,
                ChestTransactionFailures.CHEST_NOT_IN_ROOM,
                ChestTransactionFailures.NO_OR_LOCKED_CHESTS,
                ChestTransactionFailures.EXCEEDS_CAPACITY,
                ChestTransactionFailures.INTERNAL_ERROR,
                ChestTransactionFailures.DATABASE_ERROR)) {
            assertTrue(ChestTransactionFailures.countsOnMonitor(reason), "reason " + reason);
        }
        for (int reason : List.of(
                ChestTransactionFailures.USER_CANCELLED,
                ChestTransactionFailures.INVALID,
                ChestTransactionFailures.TIMEOUT,
                ChestTransactionFailures.TRADE_CANCELLED,
                ChestTransactionFailures.ALREADY_TRADING,
                ChestTransactionFailures.INSUFFICIENT_FUNDS,
                ChestTransactionFailures.EMPTY,
                ChestTransactionFailures.TOO_FAST,
                ChestTransactionFailures.TOO_MANY_OFFERS)) {
            assertFalse(ChestTransactionFailures.countsOnMonitor(reason), "reason " + reason);
        }

        ChestTransactionFailures.noteOnMonitor(null, ChestTransactionFailures.INTERNAL_ERROR, "x", 1);
        ChestTransactionFailures.noteOnMonitor(this.room, ChestTransactionFailures.TIMEOUT, "x", 1);
        this.verifyNothingCountedOnTheMonitor();
    }

    /** An earnings window that keeps what it is paid; off without {@code windowOn}. */
    private static final class Earnings implements polaris.hotel.earnings.WiredEarnings.Store {
        private final Map<String, Integer> paid = new HashMap<>();
        private boolean failing;

        @Override
        public void add(int userId, String category, int credits) throws java.sql.SQLException {
            if (this.failing) throw new java.sql.SQLException("down");
            this.paid.merge(userId + ":" + category, credits, Integer::sum);
        }

        @Override
        public int pending(int userId, String category) {
            return this.paid.getOrDefault(userId + ":" + category, 0);
        }

        @Override
        public boolean take(int userId, String category, int credits) {
            return false;
        }
    }

    private static void withEarnings(boolean windowOn, Earnings store, Runnable body) {
        polaris.hotel.earnings.EarningsCenterManager.ConfigSource config =
                mock(polaris.hotel.earnings.EarningsCenterManager.ConfigSource.class);
        when(config.getBoolean(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenReturn(windowOn);
        var previous =
                polaris.hotel.earnings.WiredEarnings.use(new polaris.hotel.earnings.WiredEarnings(config, store));
        try {
            body.run();
        } finally {
            polaris.hotel.earnings.WiredEarnings.use(previous);
        }
    }

    private static InteractionWiredChestCurrency coinChest(int id, int capacity) {
        InteractionWiredChestCurrency chest =
                wiredChest(new InteractionWiredChestCurrency(id, OWNER, chestFurni(), "", 0, 0));
        chest.getContents().setCapacity(capacity);
        return chest;
    }

    private boolean donate(List<InteractionWiredChest> chests, Integer... items) {
        WiredTradingManager manager = new WiredTradingManager(this.room);
        assertNotNull(manager.openDonation(this.user, "", "games", 60, chests));
        assertEquals(items.length, manager.offer(this.user, List.of(items), false));
        return this.acceptAndConfirm(manager);
    }

    @Test
    void furniPastAFullChestGoToItsOwner() {
        InteractionWiredChestFurni furni =
                wiredChest(new InteractionWiredChestFurni(40, OWNER, chestFurni(), "", 0, 0));
        furni.getContents().setCapacity(1);
        give(301, "chair", 3);
        give(302, "table", 4);
        give(303, "lamp", 5);

        assertTrue(this.donate(List.of(furni), 301, 302, 303));

        assertEquals(1, furni.getContents().furniItemCount());
        assertEquals(2, this.store.inventoryCount(OWNER));
        assertEquals(0, this.store.inventoryCount(PLAYER));
    }

    @Test
    void aChestThatKeepsNothingPassesEverythingOn() {
        InteractionWiredChestCurrency coins = coinChest(30, 0);
        Earnings earnings = new Earnings();
        give(301, "CF_50", 1);
        withEarnings(true, earnings, () -> assertTrue(this.donate(List.of(coins), 301)));

        assertEquals(0, coins.getContents().getCoins());
        assertEquals(Map.of(OWNER + ":wired_chest", 50), earnings.paid);
    }

    @Test
    void coinsFillTheOtherChestsBeforeTheOwnerGetsTheRest() {
        InteractionWiredChestCurrency first = coinChest(30, 10);
        InteractionWiredChestCurrency second = coinChest(31, 15);
        Earnings earnings = new Earnings();
        give(301, "CF_50", 1);
        withEarnings(true, earnings, () -> assertTrue(this.donate(List.of(first, second), 301)));

        assertEquals(10, first.getContents().getCoins());
        assertEquals(15, second.getContents().getCoins());
        assertEquals(Map.of(OWNER + ":wired_chest", 25), earnings.paid);
    }

    @Test
    void coinsThatCannotReachTheOwnerAreRefusedAsBefore() {
        InteractionWiredChestCurrency coins = coinChest(30, 10);
        Earnings earnings = new Earnings();
        give(301, "CF_50", 1);
        withEarnings(false, earnings, () -> assertFalse(this.donate(List.of(coins), 301)));

        assertEquals(0, coins.getContents().getCoins());
        assertTrue(this.inventory.containsKey(301), "the player has the furni back");
        assertEquals(
                ChestTransactionFailures.CHEST_FULL,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
    }

    @Test
    void coinsTheEarningsWindowRefusesStayInTheChest() {
        InteractionWiredChestCurrency coins = coinChest(30, 10);
        Earnings earnings = new Earnings();
        earnings.failing = true;
        give(301, "CF_50", 1);
        withEarnings(true, earnings, () -> assertTrue(this.donate(List.of(coins), 301)));

        assertEquals(50, coins.getContents().getCoins(), "over its capacity, never lost");
    }

    @Test
    void aRefusedTradePassesNothingOn() {
        InteractionWiredChestCurrency coins = coinChest(30, 0);
        InteractionWiredChestFurni trophies = this.trophyChest(2);
        Earnings earnings = new Earnings();
        give(301, "CF_30", 1);
        withEarnings(true, earnings, () -> {
            WiredTradingManager manager = new WiredTradingManager(this.room);
            manager.open(this.user, this.thirtyCoinsForTrophies(5), 1, "", "generic", 60, List.of(coins, trophies));
            manager.offer(this.user, List.of(301), false);
            assertFalse(this.acceptAndConfirm(manager));
        });
        assertTrue(earnings.paid.isEmpty());
        assertTrue(this.inventory.containsKey(301));
    }

    @Test
    void theCoinsOfOnePacketAreAddedUpAgainstTheChestsRoom() {
        InteractionWiredChestCurrency chest = coinChest(10, 100);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(101, "CF_50", 1);
        give(102, "CF_50", 1);
        give(103, "CF_10", 2);

        manager.openDeposit(this.user, chest, 300);

        assertEquals(2, manager.offer(this.user, List.of(101, 102, 103), false), "110 coins do not fit in 100");
        assertEquals(List.of(WiredTradeErrorComposer.EXCEEDS_CAPACITY), this.tradeErrors());
        assertTrue(this.inventory.containsKey(103));
    }

    @Test
    void aDepositEndsAtItsTimeoutWithTheOfferBack() {
        polaris.threading.ThreadPooling threading = mock(polaris.threading.ThreadPooling.class);
        InteractionWiredChestFurni chest = new InteractionWiredChestFurni(20, OWNER, chestFurni(), "", 0, 0);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(201, "chair", 3);

        try (MockedStatic<polaris.Emulator> emulator = mockStatic(polaris.Emulator.class)) {
            emulator.when(polaris.Emulator::getThreading).thenReturn(threading);
            manager.openDeposit(this.user, chest, 300);
        }
        verify(threading).run(any(Runnable.class), org.mockito.ArgumentMatchers.eq(300_250L));

        manager.offer(this.user, List.of(201), false);
        assertTrue(manager.expire(this.user, manager.getSession(this.user), System.currentTimeMillis() + 300_250L));
        assertNull(manager.getSession(this.user));
        assertTrue(this.inventory.containsKey(201), "the chair went back");
        assertEquals(
                ChestTransactionFailures.TIMEOUT,
                failureId(this.sent(WiredTradeCancelledComposer.class).getFirst()));
    }

    @Test
    void anOfferTheChestsCannotRewardIsNotAcceptable() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        InteractionWiredChestFurni trophies = this.trophyChest(1);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        give(301, "CF_10", 1);
        give(302, "CF_20", 2);
        manager.open(this.user, this.thirtyCoinsForTrophies(2), 1, "", "generic", 60, List.of(coins, trophies));

        manager.offer(this.user, List.of(301), false);
        assertFalse(this.met(manager));
        verify(this.client, org.mockito.Mockito.never()).sendResponse(any(WiredTradeErrorComposer.class));

        manager.offer(this.user, List.of(302), false);
        WiredTradingSession session = manager.getSession(this.user);
        assertTrue(session.accept(0L));
        assertFalse(this.met(manager), "one trophy in stock, two promised");
        assertEquals(List.of(6), this.tradeErrors(), "no funds available");
        assertEquals(WiredTradingSession.STATE_ADDING_ITEMS, session.getState(), "no countdown runs on it");
    }

    @Test
    void aContractsOutcomeNamesTheContractItRanOn() {
        InteractionWiredChestCurrency coins =
                wiredChest(new InteractionWiredChestCurrency(30, OWNER, chestFurni(), "", 0, 0));
        UserItem contract = mock(UserItem.class);
        when(this.room.getUserItem(77)).thenReturn(contract);
        WiredTradingManager manager = new WiredTradingManager(this.room);
        this.openTrophyTrade(manager, coins, this.trophyChest(1));

        manager.cancel(this.user, WiredTradingSession.FAILURE_SILENT);

        assertEquals(contract, this.lastEvent().getSourceItem().orElseThrow());
    }
}
