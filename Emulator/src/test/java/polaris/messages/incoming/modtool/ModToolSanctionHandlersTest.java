package polaris.messages.incoming.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.modtool.HousekeepingAuditLog;
import polaris.hotel.modtool.ModToolDefaultSanction;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ModToolPickedSanction;
import polaris.hotel.modtool.ModToolTicketState;
import polaris.hotel.modtool.ModToolTicketType;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;
import polaris.messages.outgoing.modtool.ModToolIssueHandledComposer;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

class ModToolSanctionHandlersTest {
    private static final int MODERATOR = 3;
    private static final int TARGET = 20;
    private static final int TOPIC = 9;

    private MockedStatic<Emulator> emulator;
    private MockedStatic<ModToolManager> rank;
    private MockedStatic<ModToolPickedSanction> picked;
    private MockedStatic<HousekeepingAuditLog> audit;
    private GameEnvironment environment;
    private ModToolManager modTools;
    private GameClient client;
    private User moderator;

    @BeforeEach
    void setUp() {
        this.environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        this.modTools = this.environment.getModToolManager();
        this.moderator = mock(User.class, RETURNS_DEEP_STUBS);
        when(this.moderator.getUserInfo().getId()).thenReturn(MODERATOR);
        when(this.moderator.getUserInfo().getUsername()).thenReturn("mod");
        when(this.moderator.hasPermission(Permission.ACC_SUPPORTTOOL)).thenReturn(true);
        this.client = mock(GameClient.class);
        when(this.client.getUser()).thenReturn(this.moderator);

        this.emulator = mockStatic(Emulator.class, RETURNS_DEEP_STUBS);
        this.emulator.when(Emulator::getGameEnvironment).thenReturn(this.environment);
        when(Emulator.getTexts().getValue(anyString())).thenReturn("text");
        when(Emulator.getConfig().getValue(anyString())).thenReturn("user");
        when(Emulator.getConfig().getValue("hotel.habboway.url", "")).thenReturn("https://example.com/way");
        this.rank = mockStatic(ModToolManager.class);
        this.rank.when(() -> ModToolManager.canModerateTarget(any(), anyInt())).thenReturn(true);
        this.picked = mockStatic(ModToolPickedSanction.class);
        this.audit = mockStatic(HousekeepingAuditLog.class);
    }

    @AfterEach
    void tearDown() {
        this.audit.close();
        this.picked.close();
        this.rank.close();
        this.emulator.close();
    }

    private void handle(MessageHandler handler, Object... fields) throws Exception {
        ByteBuf buffer = Unpooled.buffer();

        for (Object field : fields) {
            if (field instanceof Integer number) {
                buffer.writeInt(number);
            } else if (field instanceof Boolean flag) {
                buffer.writeBoolean(flag);
            } else {
                byte[] text = ((String) field).getBytes(StandardCharsets.UTF_8);
                buffer.writeShort(text.length).writeBytes(text);
            }
        }

        handler.client = this.client;
        handler.packet = new ClientMessage(1, buffer);
        handler.handle();
    }

    private List<MessageComposer> sent() {
        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.client, atLeast(0)).sendResponse(sent.capture());
        return sent.getAllValues();
    }

    private void assertResult(MessageComposer composer, boolean success) {
        assertInstanceOf(ModeratorActionResultComposer.class, composer);
        ByteBuf packet = composer.compose().get();
        packet.skipBytes(6);
        assertEquals(TARGET, packet.readInt());
        assertEquals(success, packet.readBoolean());
    }

    @Test
    void theReportASanctionWasGivenForIsKept() throws Exception {
        this.picked
                .when(() -> ModToolPickedSanction.ban(any(), anyInt(), anyString(), anyInt(), anyInt()))
                .thenReturn(true);

        this.handle(new ModToolSanctionBanEvent(), TARGET, "why", TOPIC, 4, false, 77);

        this.picked.verify(() -> ModToolPickedSanction.ban(this.moderator, TARGET, "why", 7 * 24 * 3600, TOPIC));
        this.audit.verify(() -> HousekeepingAuditLog.log(
                eq(MODERATOR), eq("mod"), eq("modtool.sanction"), eq(TARGET), eq("type=BAN issue=77 topic=9"), any()));
        this.assertResult(this.sent().getFirst(), true);
    }

    @Test
    void aHundredYearsTakesTheComputerTooUnlessItIsAvatarOnly() throws Exception {
        this.handle(new ModToolSanctionBanEvent(), TARGET, "why", TOPIC, 6, false);
        this.picked.verify(() ->
                ModToolPickedSanction.banWithComputer(eq(this.moderator), eq(TARGET), eq("why"), anyInt(), eq(TOPIC)));

        this.handle(new ModToolSanctionBanEvent(), TARGET, "why", TOPIC, 106, false);
        this.picked.verify(
                () -> ModToolPickedSanction.ban(eq(this.moderator), eq(TARGET), eq("why"), anyInt(), eq(TOPIC)));
    }

    @Test
    void withoutAReportNothingIsLogged() throws Exception {
        this.picked
                .when(() -> ModToolPickedSanction.mute(any(), anyInt(), anyString(), anyInt()))
                .thenReturn(true);

        this.handle(new ModToolSanctionMuteEvent(), TARGET, "why", TOPIC);

        this.picked.verify(() -> ModToolPickedSanction.mute(this.moderator, TARGET, "why", 1));
        this.audit.verifyNoInteractions();
        this.assertResult(this.sent().getFirst(), true);
    }

    @Test
    void aRefusedActionIsAnswered() throws Exception {
        this.rank.when(() -> ModToolManager.canModerateTarget(any(), anyInt())).thenReturn(false);

        when(this.modTools.pickedTicketOf(anyInt(), anyInt())).thenReturn(null);

        this.handle(new ModToolSanctionAlertEvent(), TARGET, "why", TOPIC);
        this.handle(new ModToolSanctionMuteEvent(), TARGET, "why", TOPIC);
        this.handle(new ModToolSanctionTradeLockEvent(), TARGET, "why", 60, TOPIC);
        this.handle(new ModToolSanctionBanEvent(), TARGET, "why", TOPIC, 4, false);
        this.handle(new ModToolKickEvent(), TARGET, "why", TOPIC);
        this.handle(new ModToolAlertEvent(), TARGET, "why");

        List<MessageComposer> sent = this.sent();
        assertEquals(6, sent.size());
        for (MessageComposer composer : sent) this.assertResult(composer, false);
        verify(this.modTools, never()).kick(any(), any(), anyString());
    }

    @Test
    void anActionThatNeedsTheUserOnlineSaysSo() throws Exception {
        when(this.environment.getUserManager().getUser(TARGET)).thenReturn(null);

        this.handle(new ModToolAlertEvent(), TARGET, "why");

        List<MessageComposer> sent = this.sent();
        assertEquals(2, sent.size());
        this.assertResult(sent.getFirst(), false);
        assertInstanceOf(ModToolIssueHandledComposer.class, sent.getLast());
    }

    private ModToolIssue issue(int id, int modId) {
        ModToolIssue issue = new ModToolIssue(id + 100, "r", TARGET, "t", 0, "", ModToolTicketType.NORMAL);
        issue.id = id;
        issue.modId = modId;
        issue.category = 5;
        issue.state = ModToolTicketState.PICKED;
        when(this.modTools.getTicket(id)).thenReturn(issue);
        return issue;
    }

    @Test
    void defaultActionClosesEveryReportOfTheWindow() throws Exception {
        ModToolIssue primary = this.issue(1, MODERATOR);
        ModToolIssue grouped = this.issue(2, MODERATOR);
        ModToolIssue another = this.issue(3, 99);
        ModToolDefaultSanction sanction = mock(ModToolDefaultSanction.class);
        when(sanction.type()).thenReturn("MUTE");
        when(sanction.apply(any(), anyInt(), anyInt(), anyString())).thenReturn(true);

        try (MockedStatic<ModToolDefaultSanction> choice = mockStatic(ModToolDefaultSanction.class)) {
            choice.when(() -> ModToolDefaultSanction.of(any(), eq(TARGET))).thenReturn(sanction);

            this.handle(new ModToolIssueDefaultSanctionEvent(), 1, 3, 1, 2, 3, -1);
        }

        verify(this.modTools).getCfhTopic(5);
        verify(sanction).apply(eq(this.moderator), eq(TARGET), anyInt(), eq(""));
        verify(this.modTools).closeTicketAsHandled(eq(primary), any());
        verify(this.modTools).closeTicketAsHandled(eq(grouped), any());
        verify(this.modTools, never()).closeTicketAsHandled(eq(another), any());
    }

    @Test
    void aDefaultActionThatCannotBeGivenLeavesTheReportOpen() throws Exception {
        this.issue(1, MODERATOR);
        ModToolDefaultSanction sanction = mock(ModToolDefaultSanction.class);

        try (MockedStatic<ModToolDefaultSanction> choice = mockStatic(ModToolDefaultSanction.class)) {
            choice.when(() -> ModToolDefaultSanction.of(any(), eq(TARGET))).thenReturn(sanction);

            this.handle(new ModToolIssueDefaultSanctionEvent(), 1, 0, 5);
        }

        verify(this.modTools, never()).closeTicketAsHandled(any(), any());
        this.assertResult(this.sent().getFirst(), false);
    }

    @Test
    void aReleasedReportIsStored() throws Exception {
        ModToolIssue issue = mock(ModToolIssue.class);
        issue.modId = MODERATOR;
        when(this.modTools.getTicket(1)).thenReturn(issue);

        this.handle(new ModToolReleaseTicketEvent(), 1, 1);

        assertEquals(ModToolTicketState.OPEN, issue.state);
        verify(issue).updateInDatabase();
    }

    @Test
    void aRoomCautionLooksDifferentFromARoomMessage() throws Exception {
        Room room = mock(Room.class);
        this.rank.when(() -> ModToolManager.caution(anyString())).thenCallRealMethod();
        when(this.moderator.getUserInfo().getCurrentRoom()).thenReturn(room);

        for (int action : new int[] {0, 1, 3, 4}) this.handle(new ModToolRoomAlertEvent(), action, "hello", "");

        ArgumentCaptor<ServerMessage> sent = ArgumentCaptor.forClass(ServerMessage.class);
        verify(room, atLeast(4)).sendComposer(sent.capture());
        assertEquals(
                List.of(
                        Outgoing.ModerationCautionComposer,
                        Outgoing.ModerationCautionComposer,
                        Outgoing.ModToolIssueHandledComposer,
                        Outgoing.ModToolIssueHandledComposer),
                sent.getAllValues().stream().map(ServerMessage::getHeader).toList());
    }

    private MockedStatic<WiredPlatform> permissionPerAction() {
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getBoolean(ModToolPermissions.SETTING, false)).thenReturn(true);
        MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class);
        platform.when(WiredPlatform::configuration).thenReturn(configuration);
        return platform;
    }

    @Test
    void withAPermissionPerActionTheToolAloneIsNotEnough() throws Exception {
        try (MockedStatic<WiredPlatform> _ = this.permissionPerAction()) {
            this.handle(new ModToolSanctionAlertEvent(), TARGET, "why", TOPIC);
            this.handle(new ModToolSanctionMuteEvent(), TARGET, "why", TOPIC);
            this.handle(new ModToolSanctionTradeLockEvent(), TARGET, "why", 60, TOPIC);
            this.handle(new ModToolSanctionBanEvent(), TARGET, "why", TOPIC, 4, false);
            this.handle(new ModToolKickEvent(), TARGET, "why", TOPIC);
            this.handle(new ModToolAlertEvent(), TARGET, "why");
            this.handle(new ModToolWarnEvent(), TARGET, "why");
        }

        List<MessageComposer> sent = this.sent();
        assertEquals(7, sent.size());
        for (MessageComposer composer : sent) this.assertResult(composer, false);
        this.picked.verifyNoInteractions();
        verify(this.modTools, never()).kick(any(), any(), anyString());
    }

    @Test
    void aBanPermissionOpensBansAndNothingElse() throws Exception {
        when(this.moderator.hasPermission(Permission.ACC_MODTOOL_USER_BAN)).thenReturn(true);
        this.picked
                .when(() -> ModToolPickedSanction.ban(any(), anyInt(), anyString(), anyInt(), anyInt()))
                .thenReturn(true);

        try (MockedStatic<WiredPlatform> _ = this.permissionPerAction()) {
            this.handle(new ModToolSanctionBanEvent(), TARGET, "why", TOPIC, 4, false);
            this.handle(new ModToolSanctionMuteEvent(), TARGET, "why", TOPIC);
        }

        List<MessageComposer> sent = this.sent();
        this.assertResult(sent.getFirst(), true);
        this.assertResult(sent.getLast(), false);
    }

    @Test
    void aDefaultSanctionNeedsThePermissionOfWhatItStandsFor() throws Exception {
        when(this.moderator.hasPermission(Permission.ACC_MODTOOL_USER_ALERT)).thenReturn(true);
        this.issue(1, MODERATOR);
        ModToolDefaultSanction ban = new ModToolDefaultSanction("BAN", "7 days ban", 168, 0, -1, "");

        try (MockedStatic<WiredPlatform> _ = this.permissionPerAction();
                MockedStatic<ModToolDefaultSanction> choice = mockStatic(ModToolDefaultSanction.class)) {
            choice.when(() -> ModToolDefaultSanction.of(any(), eq(TARGET))).thenReturn(ban);

            this.handle(new ModToolIssueDefaultSanctionEvent(), 1, 0, 5);
            this.handle(new ModToolDefaultSanctionEvent(), TARGET, TOPIC, "why");
        }

        List<MessageComposer> sent = this.sent();
        assertEquals(2, sent.size());
        for (MessageComposer composer : sent) this.assertResult(composer, false);
        this.picked.verifyNoInteractions();
        verify(this.modTools, never()).closeTicketAsHandled(any(), any());
    }

    @Test
    void chatlogsReportsAndRoomActionsHaveTheirOwnPermissionToo() throws Exception {
        Room room = mock(Room.class);
        when(this.moderator.getUserInfo().getCurrentRoom()).thenReturn(room);
        when(this.environment.getRoomManager().getRoom(anyInt())).thenReturn(room);
        this.issue(1, 0);

        try (MockedStatic<WiredPlatform> _ = this.permissionPerAction()) {
            this.handle(new ModToolRequestRoomChatlogEvent(), 0, 5);
            this.handle(new ModToolRequestRoomUserChatlogEvent(), TARGET);
            this.handle(new ModToolRequestUserChatlogEvent(), TARGET);
            this.handle(new ModToolRequestRoomInfoEvent(), 5);
            this.handle(new ModToolRequestIssueChatlogEvent(), 1);
            this.handle(new ModToolPickTicketEvent(), 1, 1);
            this.handle(new ModToolRoomAlertEvent(), 3, "hello", "");
            this.handle(new ModToolChangeRoomSettingsEvent(), 5, 0, 0, 1);
        }

        List<MessageComposer> sent = this.sent();
        assertEquals(8, sent.size());
        for (MessageComposer composer : sent) assertInstanceOf(ModToolIssueHandledComposer.class, composer);
        verify(this.modTools, never()).tryPickTicket(any(), any(), any());
        verify(this.modTools, never()).roomAction(any(), any(), anyBoolean(), anyBoolean(), anyBoolean());
        verify(room, never()).sendComposer(any());
    }
}
