package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.items.interactions.wired.triggers.WiredTriggerUserClicksUser;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wiredofficial.ContextMenuRoom.Edit;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.rooms.items.ClickFurniEvent;
import polaris.messages.incoming.rooms.users.ClickUserEvent;
import polaris.messages.incoming.wired.WiredUserSelectedEvent;
import polaris.messages.incoming.wiredofficial.WiredContextMenuClickEvent;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;
import polaris.messages.outgoing.users.InClientLinkComposer;
import polaris.messages.outgoing.wired.WiredClickUserResponseComposer;
import polaris.messages.outgoing.wiredofficial.WiredFurniContextMenuComposer;

/** The packets of the wired context menu: 3122 / 10020 for a unit click, 6002 / 3571 for a furni, 1390 for a row. */
class WiredContextMenuHandlersTest {
    private ContextMenuRoom world;
    private User viewer;
    private User other;
    private List<MessageComposer> sent;
    private MockedStatic<WiredManager> manager;
    private int clickUserFired;
    private boolean clickUserBlocks;
    private final List<WiredEvent> raised = new ArrayList<>();

    @BeforeEach
    void setUp() {
        this.world = new ContextMenuRoom();
        this.viewer = this.world.user(1);
        this.other = this.world.user(2);
        this.sent = ContextMenuRoom.sent(this.viewer);
        this.manager = mockStatic(WiredManager.class);
        this.manager
                .when(() ->
                        WiredManager.triggerUserClicksUser(any(Room.class), any(RoomUnit.class), any(RoomUnit.class)))
                .thenAnswer(call -> {
                    this.clickUserFired++;
                    WiredTriggerUserClicksUser.applyRuntimeOptions(call.getArgument(1), this.clickUserBlocks, false);
                    return true;
                });
        this.manager
                .when(() -> WiredManager.handleEvent(any(WiredEvent.class)))
                .thenAnswer(call -> this.raised.add(call.getArgument(0)));
    }

    @AfterEach
    void tearDown() {
        this.manager.close();
    }

    private void handle(MessageHandler handler, ByteBuf body) throws Exception {
        handler.client = this.viewer.getClient();
        handler.packet = new ClientMessage(0, body);
        handler.handle();
    }

    private void userSelected(int index) throws Exception {
        this.handle(new WiredUserSelectedEvent(), Unpooled.buffer().writeInt(index));
    }

    private void clickUser(int index) throws Exception {
        this.handle(new ClickUserEvent(), Unpooled.buffer().writeInt(index));
    }

    /** The 3122 answer: index, openMenu, rows. */
    private record Answer(int index, boolean openMenu, List<WiredContextMenuRow> rows) {}

    private Answer lastAnswer() {
        MessageComposer composer = this.sent.stream()
                .filter(WiredClickUserResponseComposer.class::isInstance)
                .reduce((_, last) -> last)
                .orElseThrow();
        ClientMessage body = ContextMenuRoom.read(composer);
        try {
            int index = body.readInt();
            boolean open = body.readBoolean();
            List<WiredContextMenuRow> rows = readRows(body);
            assertEquals(0, body.bytesAvailable());
            return new Answer(index, open, rows);
        } finally {
            body.release();
        }
    }

    private static List<WiredContextMenuRow> readRows(ClientMessage body) {
        List<WiredContextMenuRow> rows = new ArrayList<>();
        for (int i = body.readInt(); i > 0; i--) {
            rows.add(new WiredContextMenuRow(body.readInt(), body.readString(), body.readBoolean()));
        }
        return rows;
    }

    private long blockMenuLinks() {
        return this.sent.stream()
                .filter(InClientLinkComposer.class::isInstance)
                .map(ContextMenuRoom::read)
                .map(body -> {
                    try {
                        return body.readString();
                    } finally {
                        body.release();
                    }
                })
                .filter("avatar-info/block-menu"::equals)
                .count();
    }

    // ---------------------------------------------------------------- 3122 / 10020

    @Test
    void userSelectedAnswersTheMenuRowsOfTheClickedUnit() throws Exception {
        this.world.item(10, 0, Edit.user("wave", "Wave at them"));
        this.userSelected(2);
        assertEquals(
                new Answer(2, true, List.of(new WiredContextMenuRow(10, "Wave at them", true))), this.lastAnswer());
        assertEquals(1, this.clickUserFired, "a client sending only 3122 fires Click User as before");
    }

    @Test
    void userSelectedAnswersPetsAndBotsWithoutFiringClickUser() throws Exception {
        this.world.item(10, 0, Edit.user("pat", "Pat"));
        this.world.pet(40, 1);
        this.world.bot(41);
        this.userSelected(40);
        assertEquals(new Answer(40, true, List.of(new WiredContextMenuRow(10, "Pat", true))), this.lastAnswer());
        this.userSelected(41);
        assertEquals(41, this.lastAnswer().index());
        assertEquals(1, this.lastAnswer().rows().size());
        assertEquals(0, this.clickUserFired);
    }

    @Test
    void anUnknownUnitOpensTheNormalMenu() throws Exception {
        this.userSelected(99);
        assertEquals(new Answer(99, true, List.of()), this.lastAnswer());
    }

    @Test
    void clickUserThenUserSelectedFiresOnceAndBothBlock() throws Exception {
        this.clickUserBlocks = true;
        this.clickUser(2);
        this.userSelected(2);
        assertEquals(1, this.clickUserFired);
        assertEquals(1, this.blockMenuLinks(), "10020 sends its block-menu link as before");
        assertEquals(false, this.lastAnswer().openMenu(), "3122 reuses the decision");
    }

    @Test
    void userSelectedThenClickUserFiresOnceAndBothBlock() throws Exception {
        this.clickUserBlocks = true;
        this.userSelected(2);
        this.clickUser(2);
        assertEquals(1, this.clickUserFired);
        assertEquals(false, this.lastAnswer().openMenu());
        assertEquals(1, this.blockMenuLinks(), "10020 still sends the link it decided on earlier");
    }

    @Test
    void anUnblockedPairOpensTheMenuAndSendsNoLink() throws Exception {
        this.clickUser(2);
        this.userSelected(2);
        assertEquals(1, this.clickUserFired);
        assertEquals(true, this.lastAnswer().openMenu());
        assertEquals(0, this.blockMenuLinks());
    }

    @Test
    void aClientSendingOnlyClickUserFiresOnEveryClick() throws Exception {
        this.clickUserBlocks = true;
        this.clickUser(2);
        this.clickUser(2);
        assertEquals(2, this.clickUserFired);
        assertEquals(2, this.blockMenuLinks());
    }

    @Test
    void aBotClickedThroughClickUserLendsItsBlockTo3122() throws Exception {
        this.world.bot(41);
        this.clickUserBlocks = true;
        this.clickUser(41);
        this.userSelected(41);
        assertEquals(1, this.clickUserFired);
        assertEquals(false, this.lastAnswer().openMenu());
    }

    // ---------------------------------------------------------------- 6002 / 3571

    private void clickFurni(int wireId) throws Exception {
        this.handle(new ClickFurniEvent(), Unpooled.buffer().writeInt(wireId).writeInt(0));
    }

    private List<Object> furniMenu() {
        MessageComposer composer = this.sent.stream()
                .filter(WiredFurniContextMenuComposer.class::isInstance)
                .reduce((_, last) -> last)
                .orElseThrow();
        assertEquals(Outgoing.WiredFurniContextMenuComposer, composer.compose().getHeader());
        ClientMessage body = ContextMenuRoom.read(composer);
        try {
            List<Object> menu = List.of(body.readInt(), readRows(body));
            assertEquals(0, body.bytesAvailable());
            return menu;
        } finally {
            body.release();
        }
    }

    @Test
    void aWallItemClickIsAnsweredWithItsMenu() throws Exception {
        this.world.wall(301);
        this.clickFurni(-301);
        assertTrue(this.sent.isEmpty(), "no furni menu in the room: no answer");

        this.world.item(10, 0, Edit.furni("open", "Open").set(43, 0));
        this.clickFurni(-301);
        assertEquals(List.of(-301, List.of(new WiredContextMenuRow(10, "Open", true))), this.furniMenu());
    }

    @Test
    void aFloorItemClickIsAnsweredWithItsMenu() throws Exception {
        UserItem table = this.world.floor(300);
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getBoolean(anyString(), anyBoolean())).thenReturn(false);
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getConfig).thenReturn(config);
            this.world.item(10, 0, Edit.furni("open", "Open").set(44, 0));
            this.clickFurni(300);
        }
        assertEquals(List.of(300, List.of(new WiredContextMenuRow(10, "Open", true))), this.furniMenu());
    }

    // ---------------------------------------------------------------- 1390

    @Test
    void aRowClickFiresTheButtonsTriggers() throws Exception {
        this.world.item(10, 0, Edit.user("wave", "Wave"));
        RoomUnit clicked = this.other.getRoomUnit();
        this.handle(
                new WiredContextMenuClickEvent(),
                Unpooled.buffer().writeBoolean(true).writeInt(clicked.getId()).writeInt(10));
        assertEquals(1, this.raised.size());
        assertEquals("context_menu:1:wave", this.raised.getFirst().getText().orElseThrow());

        this.handle(
                new WiredContextMenuClickEvent(),
                Unpooled.buffer().writeBoolean(false).writeInt(clicked.getId()).writeInt(10));
        assertEquals(1, this.raised.size(), "a user-menu row clicked as a furni does nothing");
    }
}
