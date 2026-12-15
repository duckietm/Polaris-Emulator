package polaris.hotel.rooms;

import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.database.SqlQueries;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.plugin.Event;
import polaris.plugin.PluginManager;

/** The room hears that rights were removed only when someone actually held them. */
class RoomRightsRemovalTest {

    @Test
    void removingRightsNobodyHeldSendsNothing() {
        Room room = mock(Room.class);
        PluginManager plugins = mock(PluginManager.class);
        when(room.pluginManager()).thenReturn(plugins);
        when(plugins.fireEvent(any(Event.class))).thenAnswer(returnsFirstArg());
        RoomRightsManager manager = new RoomRightsManager(
                room, IntArrayList.of(2), new Int2ObjectOpenHashMap<>(), new Int2IntOpenHashMap());

        manager.removeRights(3);

        verify(room, never()).sendComposer(any(ServerMessage.class));
    }

    /** A remove for someone without rights, or for the owner, used to send all their furni back to the inventory. */
    @Test
    void onlyRightsReallyTakenSendTheFurniBack() {
        Room room = mock(Room.class);
        RoomItemManager items = mock(RoomItemManager.class);
        PluginManager plugins = mock(PluginManager.class);
        when(room.pluginManager()).thenReturn(plugins);
        when(room.getItemManager()).thenReturn(items);
        when(room.getOwnerId()).thenReturn(1);
        when(plugins.fireEvent(any(Event.class))).thenAnswer(returnsFirstArg());
        RoomRightsManager manager = spy(new RoomRightsManager(
                room, IntArrayList.of(1, 2), new Int2ObjectOpenHashMap<>(), new Int2IntOpenHashMap()));
        doNothing().when(manager).refreshRightsForUser(any(User.class));
        for (int id = 1; id <= 3; id++) {
            User user = mock(User.class, RETURNS_DEEP_STUBS);
            when(user.getUserInfo().getId()).thenReturn(id);
            when(room.getUser(id)).thenReturn(user);
        }

        try (MockedStatic<SqlQueries> ignored = mockStatic(SqlQueries.class)) {
            manager.removeRights(3);
            manager.removeRights(1);
            verify(items, never()).ejectUserFurni(org.mockito.ArgumentMatchers.anyInt());

            manager.removeRights(2);
            verify(items).ejectUserFurni(2);
        }
    }
}
