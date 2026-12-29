package polaris.hotel.rooms.variables;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.extra.WiredExtraUserVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraVariableReference;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.variables.RoomUserVariableStore.Holder;
import polaris.hotel.rooms.variables.RoomUserVariableStore.Order;
import polaris.hotel.rooms.variables.RoomUserVariableStore.Write;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/** Users in the room are served live, absent users from their saved rows, and the two never race. */
class RoomUserVariableStoreTest {
    private static final int ROOM = 44;
    private static final int OTHER_ROOM = 45;
    private static final int POINTS = 10;
    private static final int TEMPORARY = 11;
    private static final int REFERENCE = 30;

    private final MemoryUserVariableRepository database = new MemoryUserVariableRepository();
    private final Map<Integer, User> present = new ConcurrentHashMap<>();
    private final AtomicInteger clock = new AtomicInteger(1_000);
    private final ExecutorService threads = Executors.newFixedThreadPool(2);
    private Room room;
    private RoomUserVariableManager manager;
    private RoomUserVariableStore store;

    @BeforeEach
    void setUp() throws Exception {
        Room room = mock(Room.class);
        WiredExtraUserVariable points = definition(POINTS, "points", WiredExtraUserVariable.AVAILABILITY_PERMANENT);
        WiredExtraUserVariable temporary = definition(TEMPORARY, "temp", WiredExtraUserVariable.AVAILABILITY_ROOM);
        this.room = room;
        RoomSpecialTypes special = mock(RoomSpecialTypes.class);
        Set<InteractionWiredExtra> extras = new LinkedHashSet<>(List.of(points, temporary));
        when(room.getId()).thenReturn(ROOM);
        when(room.getWiredTimezone()).thenReturn("UTC");
        when(room.getRoomSpecialTypes()).thenReturn(special);
        when(special.getExtras()).thenReturn(extras);
        when(special.getExtras(0, 0)).thenReturn(extras);
        when(special.getExtra(POINTS)).thenReturn(points);
        when(special.getExtra(TEMPORARY)).thenReturn(temporary);
        WiredExtraVariableReference reference = mock(WiredExtraVariableReference.class);
        when(reference.getId()).thenReturn(REFERENCE);
        when(reference.getVariableName()).thenReturn("shared");
        when(reference.isUserReference()).thenReturn(true);
        when(reference.hasValue()).thenReturn(true);
        when(reference.getSourceRoomId()).thenReturn(OTHER_ROOM);
        when(reference.getSourceVariableItemId()).thenReturn(POINTS);
        when(special.getExtra(REFERENCE)).thenReturn(reference);
        when(room.getArrayVariableManager()).thenReturn(mock(RoomArrayVariableManager.class));
        when(room.getUser(anyInt())).thenAnswer(call -> this.present.get(call.<Integer>getArgument(0)));
        when(room.getUser(anyString()))
                .thenAnswer(call -> this.present.values().stream()
                        .filter(user -> user.getUserInfo().getUsername().equals(call.getArgument(0)))
                        .findFirst()
                        .orElse(null));
        this.manager = new RoomUserVariableManager(room, this.database, this.clock::get);
        when(room.getUserVariableManager()).thenReturn(this.manager);
        this.store = this.manager.getStore();
    }

    @AfterEach
    void tearDown() {
        this.threads.shutdownNow();
    }

    @Test
    void absentUsersAreServedFromTheirSavedRows() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        this.database.save(ROOM, 7, TEMPORARY, 1, 100, 200);
        this.database.save(OTHER_ROOM, 8, POINTS, 9, 100, 200);
        this.database.usernames.put(7, "dave");
        this.database.usernames.put(8, "erin");

        assertTrue(this.store.participates(7));
        assertFalse(this.store.participates(8), "a row in another room does not count");
        assertFalse(this.store.participates(9));
        assertEquals("dave", this.store.name(7));
        assertEquals(7, this.store.userIdByName("dave"));
        assertEquals(0, this.store.userIdByName("erin"));

        assertEquals(new RoomUserVariableStore.Value(5, 100, 200), this.store.get(7, POINTS));
        assertNull(this.store.get(7, TEMPORARY), "only saved variables are read from rows");
        assertEquals(Map.of(POINTS, new RoomUserVariableStore.Value(5, 100, 200)), this.store.all(7, List.of(POINTS)));

        assertEquals(Write.WRITTEN, this.store.put(7, POINTS, 12));
        assertEquals(new RoomUserVariableStore.Value(12, 100, 1_000), this.store.get(7, POINTS));
        this.clock.set(1_500);
        assertEquals(Write.WRITTEN, this.store.update(7, POINTS, 13));
        assertEquals(new RoomUserVariableStore.Value(13, 100, 1_500), this.store.get(7, POINTS));
        assertEquals(Write.NOT_SAVED, this.store.put(7, TEMPORARY, 3));
        assertEquals(1, this.database.row(ROOM, 7, TEMPORARY).value());

        assertEquals(Write.WRITTEN, this.store.remove(7, POINTS));
        assertNull(this.database.row(ROOM, 7, POINTS));
        assertEquals(Write.NOT_HELD, this.store.remove(7, POINTS));
        assertEquals(Write.NOT_HELD, this.store.update(7, POINTS, 1));

        assertEquals(9, this.database.row(OTHER_ROOM, 8, POINTS).value(), "other rooms are never touched");
        assertFalse(this.manager.hasVariable(7, POINTS), "nothing is left in the live store");
    }

    @Test
    void aUserReferencePagesTheSourceRoomsSavedRowsOfTheSharedVariable() {
        this.database.save(OTHER_ROOM, 7, POINTS, 5, 100, 200);
        this.database.save(OTHER_ROOM, 8, POINTS, 9, 100, 300);
        this.database.save(ROOM, 9, POINTS, 50, 100, 200);
        this.database.usernames.put(7, "dave");
        this.database.usernames.put(8, "erin");

        assertEquals(new RoomUserVariableStore.SavedRows(OTHER_ROOM, POINTS), this.store.savedRows(REFERENCE));
        assertEquals(new RoomUserVariableStore.SavedRows(ROOM, POINTS), this.store.savedRows(POINTS));
        assertNull(this.store.savedRows(TEMPORARY));

        assertEquals(2, this.store.count(REFERENCE), "this room's own rows of its variable are not the shared ones");
        List<Holder> page = this.store.page(REFERENCE, Order.VALUE, true, 0, 10);
        assertEquals(List.of(8, 7), page.stream().map(Holder::userId).toList());
        assertEquals("erin", page.getFirst().name());
        assertEquals(9, page.getFirst().value());
    }

    @Test
    void theOverviewListsAbsentPlayersAndThePetsInTheRoom() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        this.database.save(ROOM, 8, POINTS, 9, 100, 300);
        this.database.usernames.put(8, "erin");
        this.enter(7, "dave");
        Pet pet = mock(Pet.class);
        when(pet.getId()).thenReturn(6);
        when(pet.getName()).thenReturn("Rex");
        when(pet.getRoomUnit()).thenReturn(mock(RoomUnit.class));
        when(this.room.getPet(6)).thenReturn(pet);
        when(this.room.getCurrentPets()).thenReturn(new Int2ObjectOpenHashMap<>(Map.of(6, pet)));
        when(this.room.getCurrentBots()).thenReturn(new Int2ObjectOpenHashMap<>());
        int rex = UserVariableHolders.ofPet(6);
        assertTrue(this.manager.assignVariable(rex, POINTS, 7, true));

        assertEquals(List.of(8, rex, 7), this.overview(RoomWiredVariableCatalog.USER_FILTER_ALL, 0, 10));
        assertEquals(List.of(rex), this.overview(RoomWiredVariableCatalog.USER_FILTER_ALL, 1, 1));
        assertEquals(List.of(8, 7), this.overview(RoomWiredVariableCatalog.USER_FILTER_HABBO, 0, 10));
        assertEquals(List.of(rex), this.overview(RoomWiredVariableCatalog.USER_FILTER_PET, 0, 10));
        assertEquals(List.of(), this.overview(RoomWiredVariableCatalog.USER_FILTER_BOT, 0, 10));
        assertEquals(
                3,
                RoomWiredVariableCatalog.holderPage(this.room, "user:" + POINTS, -1, 0, 0, 1)
                        .total());
    }

    private List<Integer> overview(int userType, int offset, int limit) {
        return RoomWiredVariableCatalog.holderPage(
                        this.room,
                        "user:" + POINTS,
                        userType,
                        RoomWiredVariableCatalog.SORT_VALUE_HIGHEST,
                        offset,
                        limit)
                .holders()
                .stream()
                .map(RoomWiredVariableCatalog.Holder::getEntityId)
                .toList();
    }

    @Test
    void figuresComeFromTheRoomOrTheUsersTable() {
        this.database.looks.put(7, "hd-180-1");
        this.database.looks.put(8, "hd-190-2");

        Map<Integer, String> figures = this.store.figures(java.util.List.of(7, 8, 9, -3));
        assertEquals("hd-180-1", figures.get(7));
        assertEquals("hd-190-2", figures.get(8));
        assertFalse(figures.containsKey(9), "unknown users are left out");
        assertFalse(figures.containsKey(-3), "pets and bots are not users");
    }

    @Test
    void savedRowWritesMoveTheChangeVersionAndReadsDoNot() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        long before = this.manager.getChangeVersion();

        this.store.get(7, POINTS);
        this.store.page(POINTS, RoomUserVariableStore.Order.VALUE, true, 0, 10);
        assertEquals(before, this.manager.getChangeVersion(), "reads change nothing");

        assertEquals(Write.WRITTEN, this.store.update(7, POINTS, 6));
        long afterUpdate = this.manager.getChangeVersion();
        assertTrue(afterUpdate > before);
        assertEquals(Write.NOT_HELD, this.store.update(8, POINTS, 6));
        assertEquals(afterUpdate, this.manager.getChangeVersion(), "a write that found nothing changes nothing");
        assertEquals(Write.WRITTEN, this.store.remove(7, POINTS));
        assertTrue(this.manager.getChangeVersion() > afterUpdate);
    }

    @Test
    void usersInTheRoomStayLiveAndKeepTheirValuesWhenTheyLeave() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        this.enter(7, "dave");

        assertEquals(5, this.store.get(7, POINTS).value());
        this.database.save(ROOM, 7, POINTS, 99, 100, 200);
        assertEquals(5, this.store.get(7, POINTS).value(), "the live value wins over the row");

        assertEquals(Write.WRITTEN, this.store.put(7, POINTS, 8));
        assertEquals(8, this.manager.getCurrentValue(7, POINTS));
        assertEquals(8, this.database.row(ROOM, 7, POINTS).value(), "live writes are stored at once");

        this.leave(7);
        assertEquals(8, this.store.get(7, POINTS).value());
        assertTrue(this.store.participates(7));
    }

    @Test
    void holderPagesMergeLiveAndSavedRowsInEveryOrder() {
        Random random = new Random(7);
        for (int user = 1; user <= 40; user++) {
            this.database.usernames.put(user, "user" + user);
            if (user % 9 != 0) {
                this.database.save(
                        ROOM, user, POINTS, random.nextInt(7) - 3, 100 + random.nextInt(5), 200 + random.nextInt(5));
            }
        }
        this.database.save(ROOM, -14, POINTS, 1, 1, 1);
        for (int user = 2; user <= 40; user += 4) {
            this.enter(user, "user" + user);
        }
        // The live store wins: a changed value, and a user in the room whose live value is gone.
        this.store.put(6, POINTS, 50);
        this.database.save(ROOM, 6, POINTS, -50, 1, 1);
        this.manager.removeVariable(10, POINTS);
        this.database.save(ROOM, 10, POINTS, 4, 1, 1);
        this.store.put(9, POINTS, 2);

        List<Holder> expected = new ArrayList<>();
        for (int user = 1; user <= 40; user++) {
            if (this.present.containsKey(user)) {
                if (this.manager.hasVariable(user, POINTS)) {
                    expected.add(new Holder(
                            user,
                            "user" + user,
                            this.manager.getCurrentValue(user, POINTS),
                            this.manager.getCreatedAt(user, POINTS),
                            this.manager.getUpdatedAt(user, POINTS)));
                }
            } else if (this.database.row(ROOM, user, POINTS) != null) {
                RoomUserVariableRepository.StoredAssignment row = this.database.row(ROOM, user, POINTS);
                expected.add(new Holder(user, "user" + user, row.value(), row.createdAt(), row.updatedAt()));
            }
        }
        assertEquals(expected.size(), this.store.count(POINTS));
        assertFalse(expected.stream().anyMatch(holder -> holder.userId() == 10));

        for (Order order : Order.values()) {
            for (boolean descending : List.of(false, true)) {
                Comparator<Holder> comparator = RoomUserVariableStore.comparator(order, descending);
                List<Holder> sorted = new ArrayList<>(expected);
                sorted.sort(comparator);
                for (int size : List.of(1, 3, 7, 50)) {
                    List<Holder> paged = new ArrayList<>();
                    for (int offset = 0; offset <= expected.size(); offset += size) {
                        paged.addAll(this.store.page(POINTS, order, descending, offset, size));
                    }
                    assertEquals(sorted, paged, order + " " + (descending ? "desc" : "asc") + " size " + size);
                }
            }
        }
    }

    @Test
    void aSavedRowWriteFinishesBeforeTheUserEnteringMeanwhileIsLoaded() throws Exception {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        CountDownLatch writing = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean first = new AtomicBoolean(true);
        this.database.beforeUpsert = () -> {
            if (first.getAndSet(false)) {
                writing.countDown();
                await(release);
            }
        };

        Future<Write> write = this.threads.submit(() -> this.store.put(7, POINTS, 42));
        assertTrue(writing.await(5, TimeUnit.SECONDS));
        Future<?> entering = this.threads.submit(() -> this.enter(7, "dave"));
        Thread.sleep(200);
        assertFalse(entering.isDone(), "loading the user waits for the saved-row write");

        release.countDown();
        assertEquals(Write.WRITTEN, write.get(5, TimeUnit.SECONDS));
        entering.get(5, TimeUnit.SECONDS);
        assertEquals(42, this.manager.getCurrentValue(7, POINTS), "the load read the written row");
        assertEquals(42, this.database.row(ROOM, 7, POINTS).value());
    }

    @Test
    void aWriteDuringTheLoadOfAnEnteringUserWaitsAndGoesLive() throws Exception {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        CountDownLatch loading = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean first = new AtomicBoolean(true);
        this.database.afterFindByUserRead = () -> {
            if (first.getAndSet(false)) {
                loading.countDown();
                await(release);
            }
        };

        Future<?> entering = this.threads.submit(() -> this.enter(7, "dave"));
        assertTrue(loading.await(5, TimeUnit.SECONDS));
        Future<Write> write = this.threads.submit(() -> this.store.put(7, POINTS, 42));
        Thread.sleep(200);
        assertFalse(write.isDone(), "the write waits while the user's rows are being loaded");

        release.countDown();
        entering.get(5, TimeUnit.SECONDS);
        assertEquals(Write.WRITTEN, write.get(5, TimeUnit.SECONDS));
        assertEquals(42, this.manager.getCurrentValue(7, POINTS), "the old row did not overwrite the write");
        assertEquals(42, this.database.row(ROOM, 7, POINTS).value());
    }

    @Test
    void aUserLeavingDuringALiveWriteKeepsTheValue() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        this.enter(7, "dave");
        AtomicBoolean first = new AtomicBoolean(true);
        this.database.beforeUpsert = () -> {
            if (first.getAndSet(false)) {
                this.leave(7);
            }
        };

        assertEquals(Write.WRITTEN, this.store.put(7, POINTS, 42));

        assertEquals(42, this.database.row(ROOM, 7, POINTS).value());
        assertFalse(this.manager.hasVariable(7, POINTS), "no live value is left behind for the absent user");
        this.enter(7, "dave");
        assertEquals(42, this.manager.getCurrentValue(7, POINTS));
    }

    @Test
    void aVariableClearedWhileAUserLoadsDoesNotComeBackFromTheOldRows() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        this.database.save(ROOM, 8, POINTS, 6, 100, 200);
        AtomicBoolean first = new AtomicBoolean(true);
        this.database.afterFindByUserRead = () -> {
            if (first.getAndSet(false)) {
                this.manager.clearAllAssignments(POINTS);
            }
        };

        this.enter(7, "dave");

        assertFalse(this.manager.hasVariable(7, POINTS));
        assertNull(this.database.row(ROOM, 8, POINTS), "absent users lose the variable too");
    }

    @Test
    void bulkClearsCountAbsentUsers() {
        this.database.save(ROOM, 7, POINTS, 5, 100, 200);
        this.database.save(ROOM, 8, POINTS, 6, 100, 200);
        this.enter(7, "dave");

        assertEquals(1, this.store.countAbsent(POINTS));
        assertEquals(2, this.store.count(POINTS));
    }

    private void enter(int userId, String name) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(userId);
        when(info.getUsername()).thenReturn(name);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getRoomUnit()).thenReturn(mock(RoomUnit.class));
        this.present.put(userId, user);
        this.manager.restorePermanentAssignments(userId);
    }

    private void leave(int userId) {
        this.present.remove(userId);
        this.manager.clearAssignmentsForUser(userId);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private static WiredExtraUserVariable definition(int id, String name, int availability) throws Exception {
        WiredExtraUserVariable definition = new WiredExtraUserVariable(id, 1, mock(Item.class), "", 0, 0);
        ResultSet set = mock(ResultSet.class);
        when(set.getString("wired_data"))
                .thenReturn(
                        "{\"variableName\":\"" + name + "\",\"hasValue\":true,\"availability\":" + availability + "}");
        definition.loadWiredData(set, null);
        return definition;
    }
}
