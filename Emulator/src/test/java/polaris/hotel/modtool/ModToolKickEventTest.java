package polaris.hotel.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.plugin.Event;
import polaris.plugin.PluginManager;
import polaris.plugin.events.support.SupportUserAlertedReason;
import polaris.plugin.events.support.SupportUserKickEvent;

class ModToolKickEventTest {
    private static final int TARGET_ID = 20;

    private MockedStatic<Emulator> emulator;
    private PluginManager plugins;
    private GameEnvironment environment;
    private final List<Event> fired = new ArrayList<>();
    private ModToolManager manager;
    private User moderator;
    private User target;
    private Room room;

    @BeforeEach
    void setUp() {
        this.plugins = mock(PluginManager.class);
        this.environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        this.emulator = mockStatic(Emulator.class);
        this.emulator.when(Emulator::getPluginManager).thenReturn(this.plugins);
        this.emulator.when(Emulator::getGameEnvironment).thenReturn(this.environment);

        this.moderator = mock(User.class, RETURNS_DEEP_STUBS);
        when(this.moderator.hasPermission(Permission.ACC_SUPPORTTOOL)).thenReturn(true);
        when(this.moderator.getUserInfo().getRank().getId()).thenReturn(7);

        this.room = mock(Room.class);
        this.target = mock(User.class, RETURNS_DEEP_STUBS);
        when(this.target.hasPermission(Permission.ACC_UNKICKABLE)).thenReturn(false);
        when(this.target.getUserInfo().getId()).thenReturn(TARGET_ID);
        when(this.target.getUserInfo().getCurrentRoom()).thenReturn(this.room);

        UserInfo targetInfo = mock(UserInfo.class, RETURNS_DEEP_STUBS);
        when(targetInfo.getRank().getId()).thenReturn(1);
        when(this.environment.getUserManager().getUserInfo(TARGET_ID)).thenReturn(targetInfo);

        this.manager = mock(ModToolManager.class, CALLS_REAL_METHODS);
        doNothing().when(this.manager).alert(any(), any(), any(), any());
    }

    @AfterEach
    void tearDown() {
        this.emulator.close();
    }

    private void pluginsDo(java.util.function.Consumer<SupportUserKickEvent> action) {
        when(this.plugins.fireEvent(any(Event.class))).thenAnswer(invocation -> {
            Event event = invocation.getArgument(0);
            this.fired.add(event);
            if (event instanceof SupportUserKickEvent kick) action.accept(kick);
            return event;
        });
    }

    @Test
    void firesTheKickEventAndUsesTheMessageAPluginLeavesIn() {
        this.pluginsDo(kick -> kick.message = "changed by a plugin");

        this.manager.kick(this.moderator, this.target, "original");

        SupportUserKickEvent event = (SupportUserKickEvent) this.fired.getFirst();
        assertSame(this.moderator, event.moderator);
        assertSame(this.target, event.target);
        verify(this.environment.getRoomManager()).leaveRoom(this.target, this.room);
        verify(this.manager).alert(this.moderator, this.target, "changed by a plugin", SupportUserAlertedReason.KICKED);
    }

    @Test
    void aCancelledKickLeavesTheUserInTheRoom() {
        this.pluginsDo(kick -> kick.setCancelled(true));

        this.manager.kick(this.moderator, this.target, "original");

        assertEquals(1, this.fired.size());
        verify(this.environment.getRoomManager(), never()).leaveRoom(any(User.class), any(Room.class));
        verify(this.manager, never()).alert(any(), any(), any(), eq(SupportUserAlertedReason.KICKED));
    }
}
