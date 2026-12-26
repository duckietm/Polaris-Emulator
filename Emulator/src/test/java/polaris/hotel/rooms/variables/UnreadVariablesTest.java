package polaris.hotel.rooms.variables;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Field;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.database.ReadRetries;
import polaris.database.ReadRetry;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.extra.WiredExtraFurniVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraRoomVariable;
import polaris.hotel.items.interactions.wired.extra.WiredExtraUserVariable;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomItemManager;
import polaris.hotel.rooms.RoomJdbcTestSupport;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredManager;

/**
 * Saved variables that could not be read are unknown, not absent: a permanent one is neither replaced nor deleted
 * until they are read, and they are read again later.
 */
class UnreadVariablesTest {
    private static final int ROOM = 44;
    private static final int USER = 7;
    private static final int FURNI = 300;
    private static final int POINTS = 10;
    private static final int TEMPORARY = 11;
    private static final int COLOUR = 20;
    private static final int SCORE = 30;

    private final FailingRepository saved = new FailingRepository();
    private final RoomJdbcTestSupport.RecordingDataSource database = new RoomJdbcTestSupport.RecordingDataSource();
    private final UserItem furni = mock(UserItem.class);
    private Room room;
    private RoomUserVariableManager users;
    private RoomFurniVariableManager furnis;
    private RoomVariableManager rooms;
    private RoomJdbcTestSupport.InstalledDatabase installed;
    private MockedStatic<WiredManager> wired;

    @BeforeEach
    void setUp() throws Exception {
        Set<InteractionWiredExtra> extras = new LinkedHashSet<>(List.of(
                define(
                        new WiredExtraUserVariable(POINTS, 1, mock(Item.class), "", 0, 0),
                        WiredExtraUserVariable.AVAILABILITY_PERMANENT),
                define(
                        new WiredExtraUserVariable(TEMPORARY, 1, mock(Item.class), "", 0, 0),
                        WiredExtraUserVariable.AVAILABILITY_ROOM),
                define(
                        new WiredExtraFurniVariable(COLOUR, 1, mock(Item.class), "", 0, 0),
                        WiredExtraFurniVariable.AVAILABILITY_PERMANENT),
                define(
                        new WiredExtraRoomVariable(SCORE, 1, mock(Item.class), "", 0, 0),
                        WiredExtraRoomVariable.AVAILABILITY_PERMANENT)));
        this.room = mock(Room.class);
        RoomSpecialTypes special = mock(RoomSpecialTypes.class);
        when(this.room.getId()).thenReturn(ROOM);
        when(this.room.getWiredTimezone()).thenReturn("UTC");
        when(this.room.getRoomSpecialTypes()).thenReturn(special);
        when(special.getExtras()).thenReturn(extras);
        when(special.getExtras(0, 0)).thenReturn(extras);
        for (InteractionWiredExtra extra : extras) {
            when(special.getExtra(extra.getId())).thenReturn(extra);
        }
        when(this.room.getArrayVariableManager()).thenReturn(mock(RoomArrayVariableManager.class));
        when(this.furni.getId()).thenReturn(FURNI);
        when(this.room.getUserItem(FURNI)).thenReturn(this.furni);

        this.users = new RoomUserVariableManager(this.room, this.saved, () -> 1000);
        this.furnis = new RoomFurniVariableManager(this.room);
        this.rooms = new RoomVariableManager(this.room);
        // A broadcast already pending: the test has no threading to schedule one on.
        for (Object manager : List.of(this.users, this.furnis, this.rooms)) {
            ((AtomicBoolean) field(manager, "broadcastRequested")).set(true);
        }
        this.database.rows(sql -> sql.contains("room_furni_wired_variables")
                ? List.of(Map.of(
                        "furni_id", FURNI, "variable_item_id", COLOUR, "value", 5, "created_at", 1, "updated_at", 2))
                : List.of(Map.of("variable_item_id", SCORE, "value", 9, "created_at", 1, "updated_at", 2)));
        this.installed = RoomJdbcTestSupport.install(this.database);
        this.wired = mockStatic(WiredManager.class);
    }

    @AfterEach
    void tearDown() throws Exception {
        this.wired.close();
        this.installed.close();
    }

    @Test
    void aUsersUnreadValueIsNotReplacedAndComesBack() throws Exception {
        this.saved.save(ROOM, USER, POINTS, 50, 1, 2);
        this.saved.fails = true;
        this.users.restorePermanentAssignments(USER);

        assertFalse(this.users.assignVariable(USER, POINTS, 1, true));
        assertTrue(this.users.assignVariable(USER, TEMPORARY, 4, true), "a temporary variable has nothing saved");
        assertEquals(50, this.saved.row(ROOM, USER, POINTS).value());

        this.saved.fails = false;
        assertFalse(this.users.hasVariable(USER, POINTS), "the next read waits");
        this.elapseUser(USER);

        assertTrue(this.users.hasVariable(USER, POINTS));
        assertEquals(50, this.users.getCurrentValue(USER, POINTS));
        assertEquals(4, this.users.getCurrentValue(USER, TEMPORARY), "what was given meanwhile stays");
        assertTrue(this.users.assignVariable(USER, POINTS, 51, true));
        assertEquals(51, this.saved.row(ROOM, USER, POINTS).value());
    }

    @Test
    void aUserEnteringARoomWithUnreadBoxesLosesNothing() throws Exception {
        this.saved.save(ROOM, USER, POINTS, 50, 1, 2);
        this.saved.save(ROOM, USER, 99, 3, 1, 2);
        when(this.room.isFurniUnread()).thenReturn(true);

        this.users.restorePermanentAssignments(USER);

        assertNotNull(this.saved.row(ROOM, USER, 99));
        assertFalse(this.users.assignVariable(USER, POINTS, 1, true));
        when(this.room.isFurniUnread()).thenReturn(false);
        this.elapseUser(USER);
        assertTrue(this.users.hasVariable(USER, POINTS));
    }

    @Test
    void aPetsUnreadValueIsNotReplaced() {
        int holder = UserVariableHolders.ofPet(5);
        Pet pet = mock(Pet.class);
        when(pet.getId()).thenReturn(5);
        when(this.room.getCurrentPets()).thenReturn(new Int2ObjectOpenHashMap<>(Map.of(5, pet)));
        this.saved.save(ROOM, holder, POINTS, 50, 1, 2);
        this.saved.fails = true;

        this.users.restoreUnitHolders();

        assertFalse(this.users.assignVariable(holder, POINTS, 1, true));
        assertEquals(50, this.saved.row(ROOM, holder, POINTS).value());
    }

    @Test
    void aUserWhoLeavesIsNotKeptAsUnread() throws Exception {
        this.saved.fails = true;
        this.users.restorePermanentAssignments(USER);

        this.users.clearAssignmentsForUser(USER);

        assertTrue(((Map<?, ?>) field(this.users, "unread")).isEmpty());
    }

    @Test
    void anUnreadFurniValueIsNotReplacedAndComesBack() throws Exception {
        this.database.failQueries(true);

        assertFalse(this.furnis.assignVariable(this.furni, COLOUR, 1, true));
        assertEquals(0, this.writes());

        this.database.failQueries(false);
        ReadRetries.elapse(RoomFurniVariableManager.class, this.furnis);
        assertEquals(5, this.furnis.getCurrentValue(FURNI, COLOUR));
        assertTrue(this.furnis.assignVariable(this.furni, COLOUR, 6, true));
        assertTrue(this.writes() > 0);
    }

    @Test
    void anUnreadRoomValueIsNotReplacedAndComesBack() throws Exception {
        this.database.failQueries(true);

        assertFalse(this.rooms.updateVariableValue(SCORE, 1));
        assertEquals(0, this.writes());

        this.database.failQueries(false);
        ReadRetries.elapse(RoomVariableManager.class, this.rooms);
        assertEquals(9, this.rooms.getCurrentValue(SCORE));
        assertTrue(this.rooms.updateVariableValue(SCORE, 10));
        assertTrue(this.writes() > 0);
    }

    @Test
    void whileFurniAreUnreadNoSavedValueCountsAsLeftOver() {
        when(this.room.isFurniUnread()).thenReturn(true);
        when(this.room.getUserItem(FURNI)).thenReturn(null);

        this.furnis.ensurePermanentAssignmentsLoaded();
        this.rooms.ensurePersistentValuesLoaded();
        assertEquals(List.of(), this.database.calls());

        when(this.room.isFurniUnread()).thenReturn(false);
        this.furnis.ensurePermanentAssignmentsLoaded();
        assertEquals(1, this.writes(), "a furni that is really gone takes its value with it");
    }

    @Test
    void aRoomsFurniAreReadOnlyWhenBothQueriesAnswer() {
        this.database.rows(_ -> List.of());
        RoomItemManager items = new RoomItemManager(this.room);
        assertFalse(items.isFurniRead());

        items.loadItems(this.database.getConnection());
        items.loadWiredData(this.database.getConnection());
        assertTrue(items.isFurniRead());

        this.database.failQueries(true);
        items.loadItems(this.database.getConnection());
        assertFalse(items.isFurniRead());
        this.database.failQueries(false);
        items.loadWiredData(this.database.getConnection());
        assertFalse(items.isFurniRead(), "the wired data alone do not make up for the furni");
    }

    private long writes() {
        return this.database.calls().stream()
                .filter(call -> !"query".equals(call.operation()))
                .count();
    }

    private void elapseUser(int userId) throws ReflectiveOperationException {
        ReadRetries.elapse((ReadRetry) ((Map<?, ?>) field(this.users, "unread")).get(userId));
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static <T extends InteractionWiredExtra> T define(T box, int availability) throws Exception {
        ResultSet set = mock(ResultSet.class);
        when(set.getString("wired_data"))
                .thenReturn("{\"variableName\":\"v" + box.getId() + "\",\"hasValue\":true,\"availability\":"
                        + availability + "}");
        box.loadWiredData(set, null);
        return box;
    }

    private static final class FailingRepository extends MemoryUserVariableRepository {
        private boolean fails;

        @Override
        List<StoredAssignment> findByUser(int roomId, int userId) {
            if (this.fails) throw sneaky(new SQLException("down"));
            return super.findByUser(roomId, userId);
        }

        @Override
        Map<Integer, List<StoredAssignment>> findUnitHolders(int roomId) {
            if (this.fails) throw sneaky(new SQLException("down"));
            return super.findUnitHolders(roomId);
        }

        /** The in-memory methods declare no checked exception, the callers expect one. */
        @SuppressWarnings("unchecked")
        private static <E extends Throwable> RuntimeException sneaky(Throwable e) throws E {
            throw (E) e;
        }
    }
}
