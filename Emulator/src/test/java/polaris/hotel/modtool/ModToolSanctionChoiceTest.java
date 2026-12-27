package polaris.hotel.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.outgoing.generic.alerts.ModerationCautionComposer;

/** What a moderator picks is what happens, and "default sanction" is what its preview says. */
class ModToolSanctionChoiceTest {
    private static final int NOW = 1_800_000_000;
    private static final int TARGET = 20;

    private MockedStatic<WiredPlatform> platform;
    private MockedStatic<ModToolManager> manager;
    private ConfigurationManager configuration;
    private GameEnvironment environment;
    private Database database;
    private ModToolSanctions sanctions;
    private User moderator;
    private User target;

    @BeforeEach
    void setUp() {
        this.configuration = mock(ConfigurationManager.class);
        this.environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        this.database = mock(Database.class, RETURNS_DEEP_STUBS);
        this.sanctions = mock(ModToolSanctions.class);
        when(this.environment.getModToolSanctions()).thenReturn(this.sanctions);
        this.moderator = mock(User.class, RETURNS_DEEP_STUBS);
        when(this.moderator.getUserInfo().getId()).thenReturn(3);
        this.target = mock(User.class, RETURNS_DEEP_STUBS);

        this.platform = mockStatic(WiredPlatform.class);
        this.platform.when(WiredPlatform::configuration).thenReturn(this.configuration);
        this.platform.when(WiredPlatform::gameEnvironment).thenReturn(this.environment);
        this.platform.when(WiredPlatform::database).thenReturn(this.database);
        this.platform.when(WiredPlatform::unixTimestamp).thenReturn(NOW);

        this.manager = mockStatic(ModToolManager.class, CALLS_REAL_METHODS);
        this.manager
                .when(() -> ModToolManager.canModerateTarget(any(), anyInt()))
                .thenReturn(true);
        this.manager
                .when(() -> ModToolManager.bumpUserSettingCounter(anyInt(), anyString()))
                .then(_ -> null);
        this.manager
                .when(() -> ModToolManager.recordCaution(anyInt(), anyInt(), anyString(), anyString(), anyInt()))
                .then(_ -> null);
    }

    @AfterEach
    void tearDown() {
        this.manager.close();
        this.platform.close();
    }

    private void online(boolean online) {
        when(this.environment.getUserManager().getUser(TARGET)).thenReturn(online ? this.target : null);
    }

    private static CfhTopic topic(int banHours, int muteHours) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getString("name")).thenReturn("the preset");
        when(row.getString("message")).thenReturn("preset text");
        when(row.getInt("ban_for")).thenReturn(banHours);
        when(row.getInt("mute_for")).thenReturn(muteHours);
        when(row.getString("ignore_target")).thenReturn("0");
        when(row.getString("action")).thenReturn("mods");
        return new CfhTopic(row, new ModToolPreset(row));
    }

    private void ladder(int lastLevel, ModToolSanctionLevelItem next) {
        when(this.configuration.getBoolean("hotel.sanctions.enabled")).thenReturn(true);
        when(this.sanctions.getSanctions(TARGET))
                .thenReturn(Map.of(
                        TARGET,
                        new ArrayList<>(
                                List.of(new ModToolSanctionItem(1, TARGET, lastLevel, 0, false, 0, 0, "earlier")))));
        when(this.sanctions.levelAfter(lastLevel)).thenReturn(next);
    }

    @Test
    void aPresetsLengthIsInHours() throws Exception {
        assertEquals(168, ModToolDefaultSanction.of(topic(168, 0), TARGET).hours());
        assertEquals("BAN", ModToolDefaultSanction.of(topic(168, 0), TARGET).type());
        assertEquals(2, ModToolDefaultSanction.of(topic(0, 2), TARGET).hours());
        assertTrue(ModToolDefaultSanction.of(topic(0, 2), TARGET).isMute());

        ModToolDefaultSanction.of(topic(168, 0), TARGET).apply(this.moderator, TARGET, 9, "");

        verify(this.environment.getModToolManager())
                .ban(TARGET, this.moderator, "preset text", 168 * 3600, ModToolBanType.ACCOUNT, 9);
    }

    @Test
    void withoutLadderOrPresetItIsAWarning() {
        this.online(true);
        ModToolDefaultSanction sanction = ModToolDefaultSanction.of(null, TARGET);

        assertEquals("ALERT", sanction.type());
        assertTrue(sanction.apply(this.moderator, TARGET, 0, "typed"));
        verify(this.target).alert("typed");

        this.online(false);
        assertFalse(sanction.apply(this.moderator, TARGET, 0, "typed"), "nobody is there to warn");
    }

    @Test
    void aWarningOpensTheHabboWayOnlyWhereTheHotelWantsIt() {
        this.online(true);
        when(this.configuration.getBoolean(ModToolPickedSanction.OPENS_HABBO_WAY))
                .thenReturn(true);

        assertTrue(ModToolPickedSanction.alert(this.moderator, TARGET, "typed"));

        verify(this.target, never()).alert(anyString());
        verify(this.target.getClient()).sendResponse(any(ModerationCautionComposer.class));
    }

    @Test
    void theLadderStepShownIsTheOneRun() throws Exception {
        this.ladder(2, new ModToolSanctionLevelItem(3, "MUTE", 6, 30));
        ModToolDefaultSanction sanction = ModToolDefaultSanction.of(topic(168, 0), TARGET);

        assertEquals("MUTE", sanction.name());
        assertEquals(6, sanction.hours());
        assertEquals(30, sanction.probationDays());
        assertTrue(sanction.apply(this.moderator, TARGET, 9, ""));

        verify(this.sanctions).run(TARGET, this.moderator, 2, 9, "preset text", 0, true, NOW + 6 * 3600);
        this.manager.verify(() -> ModToolManager.recordCaution(TARGET, 3, "MUTE", "preset text", 6));
        verify(this.environment.getModToolManager(), never())
                .ban(anyInt(), any(), anyString(), anyInt(), any(), anyInt());
    }

    @Test
    void aPickedMuteTellsTheUserWhyAndIgnoresTheLadder() {
        this.online(true);
        this.ladder(0, new ModToolSanctionLevelItem(1, "BAN", 720, 30));

        assertTrue(ModToolPickedSanction.mute(this.moderator, TARGET, "why", 1));

        verify(this.target).mute(3600, false);
        verify(this.target).alert("why");
        verify(this.sanctions, never())
                .run(anyInt(), any(), anyInt(), anyInt(), anyString(), anyInt(), eq(true), anyInt());
    }

    @Test
    void aUserWhoCannotBeMutedIsReportedAsSuch() {
        this.online(true);
        when(this.target.hasPermission(Permission.ACC_NOMUTE)).thenReturn(true);

        assertFalse(ModToolPickedSanction.mute(this.moderator, TARGET, "why", 1));
        verify(this.target, never()).alert(anyString());
    }

    @Test
    void anOfflineUserIsMutedAndTradeLockedToo() throws Exception {
        this.online(false);

        try (MockedStatic<ModToolSanctions> offline = mockStatic(ModToolSanctions.class)) {
            assertTrue(ModToolPickedSanction.mute(this.moderator, TARGET, "why", 1));
            offline.verify(() -> ModToolSanctions.muteOffline(TARGET, 3600));
        }

        PreparedStatement lock = mock(PreparedStatement.class);
        when(lock.executeUpdate()).thenReturn(1);
        when(this.database.getDataSource().getConnection().prepareStatement(ModToolPickedSanction.TRADE_LOCK_SQL))
                .thenReturn(lock);

        assertTrue(ModToolPickedSanction.tradeLock(this.moderator, TARGET, "why", 604_800));
        verify(lock).setInt(3, NOW + 604_800);
        this.manager.verify(() -> ModToolManager.bumpUserSettingCounter(TARGET, "tradelock_amount"));
    }

    @Test
    void aBanWithTheComputerNeedsAKnownComputer() {
        this.online(true);
        when(this.target.getUserInfo().getMachineID()).thenReturn("abc");
        ModToolPickedSanction.banWithComputer(this.moderator, TARGET, "why", 60, 9);
        verify(this.environment.getModToolManager()).ban(TARGET, this.moderator, "why", 60, ModToolBanType.MACHINE, 9);

        when(this.target.getUserInfo().getMachineID()).thenReturn("");
        ModToolPickedSanction.banWithComputer(this.moderator, TARGET, "why", 60, 9);
        verify(this.environment.getModToolManager()).ban(TARGET, this.moderator, "why", 60, ModToolBanType.ACCOUNT, 9);
    }

    @Test
    void nobodyOfAHigherRankIsSanctioned() {
        this.online(true);
        this.manager
                .when(() -> ModToolManager.canModerateTarget(any(), anyInt()))
                .thenReturn(false);

        assertFalse(ModToolPickedSanction.alert(this.moderator, TARGET, "why"));
        assertFalse(ModToolPickedSanction.mute(this.moderator, TARGET, "why", 1));
        assertFalse(ModToolPickedSanction.tradeLock(this.moderator, TARGET, "why", 60));
        verify(this.target, never()).alert(anyString());
    }
}
