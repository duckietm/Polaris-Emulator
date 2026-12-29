package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.variables.RoomFurniVariableManager;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.rooms.variables.RoomVariableManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;

/** The inspection tab reads and changes the built-in variables by their official id, next to the room's own ones. */
class WiredObjectVariableWritesTest {
    private static final int FURNI = 501;
    private static final int INDEX = 3;
    private static final int USER = 7;
    private static final String STATE = "-110";
    private static final String CAN_MOVE_FREELY = "-2000";
    private static final String OWNER_ID = "-180";
    private static final String HAS_RIGHTS = "-221";
    private static final String HANDITEM = "-240";

    private final Set<Integer> free = new HashSet<>();
    private final Set<Integer> rights = new HashSet<>();
    private final RoomUnit unit = mock(RoomUnit.class);
    private final UserItem item = mock(UserItem.class);
    private Room room;

    @BeforeEach
    void setUp() {
        this.room = mock(Room.class);
        RoomSpecialTypes types = mock(RoomSpecialTypes.class);
        when(this.room.getRoomSpecialTypes()).thenReturn(types);
        when(this.room.getUserCount()).thenReturn(4);

        RoomFurniVariableManager furni = mock(RoomFurniVariableManager.class);
        when(furni.createSnapshot()).thenReturn(new RoomFurniVariableManager.Snapshot(1, List.of(), List.of()));
        when(this.room.getFurniVariableManager()).thenReturn(furni);
        RoomUserVariableManager users = mock(RoomUserVariableManager.class);
        when(users.createSnapshot()).thenReturn(new RoomUserVariableManager.Snapshot(1, List.of(), List.of()));
        when(this.room.getUserVariableManager()).thenReturn(users);
        RoomVariableManager globals = mock(RoomVariableManager.class);
        when(globals.createSnapshot()).thenReturn(new RoomVariableManager.Snapshot(1, List.of(), List.of()));
        when(this.room.getRoomVariableManager()).thenReturn(globals);

        RoomWiredRuntime runtime = mock(RoomWiredRuntime.class);
        when(this.room.getWiredRuntime()).thenReturn(runtime);
        when(runtime.getProjectileFlights()).thenReturn(mock(WiredProjectileFlights.class));
        when(runtime.getHabbicons()).thenReturn(mock(WiredHabbicons.class));
        when(runtime.movesFreely(this.item)).thenAnswer(_ -> this.free.contains(FURNI));
        when(runtime.setMovesFreely(any(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenAnswer(call -> call.getArgument(1) ? this.free.add(FURNI) : this.free.remove(FURNI));

        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(this.item.getId()).thenReturn(FURNI);
        when(this.item.getBaseItem()).thenReturn(base);
        when(this.item.getExtradata()).thenReturn("2");
        when(this.item.getUserId()).thenReturn(USER);
        when(this.room.getUserItem(FURNI)).thenReturn(this.item);

        User user = mock(User.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(USER);
        when(user.getUserInfo()).thenReturn(info);
        when(this.unit.getId()).thenReturn(INDEX);
        when(this.unit.getRoomUnitType()).thenReturn(RoomUnitType.USER);
        when(this.room.getRoomUnits()).thenReturn(Set.of(this.unit));
        when(this.room.getUser(this.unit)).thenReturn(user);
        when(this.room.getGuildRightLevel(user)).thenReturn(RoomRightLevels.NONE);
        when(this.room.hasRights(user)).thenAnswer(_ -> this.rights.contains(USER));
        org.mockito.Mockito.doAnswer(call -> this.rights.add(call.getArgument(0)))
                .when(this.room)
                .giveRights(anyInt());
        org.mockito.Mockito.doAnswer(call -> this.rights.remove(call.<Integer>getArgument(0)))
                .when(this.room)
                .removeRights(anyInt());
    }

    @Test
    void theObjectsCarryTheirBuiltInVariables() {
        var furni = this.values(WiredObjectInspection.TYPE_FURNI, FURNI);
        assertEquals(2, furni.get(STATE));
        assertEquals(USER, furni.get(OWNER_ID));
        assertTrue(furni.containsKey("@opacity"), "our own variables go by their name");
        assertFalse(furni.containsKey(CAN_MOVE_FREELY));

        var user = this.values(WiredObjectInspection.TYPE_USER, INDEX);
        assertEquals(INDEX, user.get("-200"));
        assertFalse(user.containsKey(HAS_RIGHTS));
        assertFalse(user.containsKey(STATE));

        assertEquals(4, this.values(WiredObjectInspection.TYPE_ROOM, 0).get("-301"));
    }

    @Test
    void aFlagIsGivenOnceAndTakenAway() {
        assertTrue(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, CAN_MOVE_FREELY, 1));
        assertEquals(0, this.values(WiredObjectInspection.TYPE_FURNI, FURNI).get(CAN_MOVE_FREELY));
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, CAN_MOVE_FREELY, 1), "it has it");
        assertTrue(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, CAN_MOVE_FREELY, 2));
        assertNull(this.values(WiredObjectInspection.TYPE_FURNI, FURNI).get(CAN_MOVE_FREELY));

        assertTrue(this.change(WiredObjectInspection.TYPE_USER, INDEX, HAS_RIGHTS, 1));
        assertTrue(this.rights.contains(USER));
        assertTrue(this.change(WiredObjectInspection.TYPE_USER, INDEX, HAS_RIGHTS, 2));
        assertFalse(this.rights.contains(USER));
    }

    @Test
    void whatCannotBeWrittenOrHeldIsRefused() {
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, OWNER_ID, 0), "read-only");
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, STATE, 2), "no flag to take away");
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, 999, STATE, 0), "no such furni");
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, HAS_RIGHTS, 1), "a user's variable");
        assertFalse(this.change(WiredObjectInspection.TYPE_USER, INDEX, HANDITEM, 0), "an empty hand has none");
        assertFalse(this.change(WiredObjectInspection.TYPE_ROOM, 0, "-300", 0), "read-only");
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, "furni:12", 0), "not held");
        assertFalse(this.change(WiredObjectInspection.TYPE_FURNI, FURNI, STATE, 9), "no such action");
        verify(this.room, never()).giveRights(anyInt());
    }

    private java.util.Map<String, Integer> values(int type, int objectId) {
        return WiredObjectInspection.inspect(this.room, type, objectId).getValues();
    }

    private boolean change(int type, int objectId, String variableId, int action) {
        return WiredObjectVariableWrites.apply(this.room, type, objectId, variableId, 1, action);
    }
}
