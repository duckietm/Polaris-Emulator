package polaris.messages.outgoing.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;

/** The seven switches of the window: tickets, chatlogs, alert, kick, ban, room alert, room kick. */
class ModToolComposerPermissionsTest {
    private static String switches(boolean perAction, String... permissions) {
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getBoolean(ModToolPermissions.SETTING, false)).thenReturn(perAction);
        User user = mock(User.class);
        for (String permission : permissions)
            when(user.hasPermission(permission)).thenReturn(true);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, RETURNS_DEEP_STUBS);
                MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            when(Emulator.getGameEnvironment().getModToolManager().getPresets().get("user"))
                    .thenReturn(Set.of());
            when(Emulator.getGameEnvironment().getModToolManager().getPresets().get("room"))
                    .thenReturn(Set.of());
            ByteBuf packet = new ModToolComposer(user).compose().get();
            packet.skipBytes(6 + 3 * 4);
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < 7; i++) result.append(packet.readBoolean() ? '1' : '0');
            return result.toString();
        }
    }

    @Test
    void theSwitchesStayAsTheyWereWhileTheSettingIsOff() {
        assertEquals("0000010", switches(false, Permission.ACC_MODTOOL_ROOM_INFO));
        assertEquals("0000001", switches(false, Permission.ACC_MODTOOL_ROOM_LOGS));
        assertEquals("0010000", switches(false, Permission.ACC_MODTOOL_USER_ALERT));
    }

    @Test
    void perActionTheRoomButtonsFollowWhatTheServerAllows() {
        assertEquals("0010010", switches(true, Permission.ACC_MODTOOL_USER_ALERT));
        assertEquals("0001001", switches(true, Permission.ACC_MODTOOL_USER_KICK));
        assertEquals("0100000", switches(true, Permission.ACC_MODTOOL_ROOM_LOGS));
        assertEquals("0100000", switches(true, Permission.ACC_MODTOOL_USER_LOGS));
        assertEquals("0000100", switches(true, Permission.ACC_MODTOOL_USER_BAN));
    }
}
