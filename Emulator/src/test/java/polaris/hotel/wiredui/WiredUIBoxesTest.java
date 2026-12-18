package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.items.interactions.InteractionWired;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wiredui.InteractionWiredUI;
import polaris.hotel.items.interactions.wiredui.WiredConditionUIIsOpen;
import polaris.hotel.items.interactions.wiredui.WiredConditionUINotOpen;
import polaris.hotel.items.interactions.wiredui.WiredEffectCloseUI;
import polaris.hotel.items.interactions.wiredui.WiredEffectOpenUI;
import polaris.hotel.items.interactions.wiredui.WiredTriggerUIClosed;
import polaris.hotel.items.interactions.wiredui.WiredTriggerUIInput;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredActionCodes;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

class WiredUIBoxesTest {
    private WiredUITestSupport world;
    private MockedStatic<WiredManager> wired;

    @BeforeEach
    void setUp() {
        this.world = new WiredUITestSupport();
        this.wired = mockStatic(WiredManager.class);
    }

    @AfterEach
    void tearDown() {
        this.wired.close();
        WiredUISupport.drop(this.world.room);
    }

    private WiredSettings settings(String text, int[] picks, int... ints) {
        WiredSettings settings = new WiredSettings(ints, text, picks, 0);
        settings.setRoom(this.world.room);
        return settings;
    }

    private static ResultSet row(String wiredData) throws Exception {
        ResultSet set = mock(ResultSet.class);
        when(set.getString("wired_data")).thenReturn(wiredData);
        return set;
    }

    /** The legacy definition's code, which comes after the int params and the selection code. */
    private int legacyCode(InteractionWired box) {
        ServerMessage message = new ServerMessage(1);
        box.serializeWiredData(message, this.world.room);
        ClientMessage body = WiredUITestSupport.read(message);
        try {
            body.readBoolean();
            body.readInt();
            int picks = body.readInt();
            for (int i = 0; i < picks; i++) body.readInt();
            body.readInt();
            body.readInt();
            body.readString();
            int ints = body.readInt();
            for (int i = 0; i < ints; i++) body.readInt();
            body.readInt();
            return body.readInt();
        } finally {
            body.release();
        }
    }

    // ==================== Triggers ====================

    @Test
    void inputTriggerSaveRules() {
        this.world.furni(10, "wf_ui_confirmation", null);
        UserItem other = mock(UserItem.class);
        when(other.getId()).thenReturn(20);
        this.world.add(other);
        WiredTriggerUIInput trigger =
                new WiredTriggerUIInput(1, 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);

        WiredSaveRefusedException noPicks = assertThrows(
                WiredSaveRefusedException.class,
                () -> trigger.saveData(this.settings("confirmation.primary", new int[0])));
        assertEquals(WiredUISupport.REQUIRE_UI_FURNITURE, noPicks.getMessage());
        assertThrows(
                WiredSaveRefusedException.class,
                () -> trigger.saveData(this.settings("confirmation.primary", new int[] {20})));
        for (String invalid : new String[] {"", "confirmation.primary\tconfirmation.primary", "keyboard.key_t", "x"}) {
            WiredSaveRefusedException refused = assertThrows(
                    WiredSaveRefusedException.class, () -> trigger.saveData(this.settings(invalid, new int[] {10})));
            assertEquals(WiredUISupport.INPUTS_INVALID, refused.getMessage());
        }
        assertEquals(List.of(), trigger.getInputs(), "nothing refused was kept");

        assertTrue(trigger.saveData(this.settings("confirmation.primary\tconfirmation.close", new int[] {10, 10})));
        assertEquals(List.of("confirmation.primary", "confirmation.close"), trigger.getInputs());
        assertEquals(List.of(10), trigger.getPicks());
        assertEquals(WiredTriggerUIInput.CODE, this.legacyCode(trigger));
    }

    @Test
    void closedTriggerNeedsPicks() {
        WiredTriggerUIClosed trigger =
                new WiredTriggerUIClosed(1, 1, WiredUITestSupport.base("wf_trg_ui_closed"), "", 0, 0);
        assertThrows(WiredSaveRefusedException.class, () -> trigger.saveData(this.settings("", new int[0])));
        this.world.furni(10, "wf_ui_notification", null);
        assertTrue(trigger.saveData(this.settings("", new int[] {10})));
        assertEquals(WiredTriggerUIClosed.CODE, this.legacyCode(trigger));
    }

    @Test
    void triggersMatchOnlyTheirPicksAndTheirEvents() {
        InteractionWiredUI picked = this.world.furni(10, "wf_ui_notification", null);
        InteractionWiredUI otherWindow = this.world.furni(11, "wf_ui_notification", null);
        WiredTriggerUIInput input = new WiredTriggerUIInput(1, 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);
        input.saveData(this.settings("notification.primary", new int[] {10}));
        WiredTriggerUIClosed closed =
                new WiredTriggerUIClosed(2, 1, WiredUITestSupport.base("wf_trg_ui_closed"), "", 0, 0);
        closed.saveData(this.settings("", new int[] {10}));

        assertTrue(input.matches(input, this.event(picked, "notification.primary")));
        assertFalse(input.matches(input, this.event(picked, "notification.close")));
        assertFalse(input.matches(input, this.event(otherWindow, "notification.primary")));
        assertFalse(input.matches(input, this.event(picked, WiredUISupport.CLOSED_EVENT_TEXT)));
        assertTrue(closed.matches(closed, this.event(picked, WiredUISupport.CLOSED_EVENT_TEXT)));
        assertFalse(closed.matches(closed, this.event(otherWindow, WiredUISupport.CLOSED_EVENT_TEXT)));
        assertFalse(closed.matches(closed, this.event(picked, "notification.primary")));
        assertFalse(closed.matches(
                closed,
                WiredEvent.builder(WiredEvent.Type.CUSTOM, this.world.room).build()));
    }

    private WiredEvent event(UserItem source, String text) {
        return WiredEvent.builder(WiredEvent.Type.CUSTOM, this.world.room)
                .sourceItem(source)
                .text(text)
                .build();
    }

    @Test
    void triggerDataSurvivesAReloadAndBadDataIsANewBox() throws Exception {
        this.world.furni(10, "wf_ui_keyboard", null);
        WiredTriggerUIInput saved = new WiredTriggerUIInput(1, 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);
        saved.saveData(this.settings("keyboard.key_space", new int[] {10}));

        WiredTriggerUIInput loaded =
                new WiredTriggerUIInput(1, 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);
        loaded.loadWiredData(row(saved.getWiredData()), this.world.room);
        assertEquals(List.of("keyboard.key_space"), loaded.getInputs());
        assertEquals(List.of(10), loaded.getPicks());

        for (String bad : new String[] {null, "", "{", "1\t2", "{\"itemIds\":\"x\"}", "{\"inputs\":[\"nope\"]}"}) {
            loaded.loadWiredData(row(bad), this.world.room);
            assertEquals(List.of(), loaded.getInputs(), String.valueOf(bad));
        }
    }

    // ==================== Conditions ====================

    @Test
    void isOpenAndNotOpenOverTheUsers() {
        InteractionWiredUI window = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "g", "1"));
        InteractionWiredUI sameGroup = this.world.furni(
                11, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "g", "2"));
        User one = this.world.user(1);
        User two = this.world.user(2);
        WiredUISupport.openWindows(this.world.room, List.of(one), List.of(sameGroup), false);

        WiredConditionUIIsOpen isOpen =
                new WiredConditionUIIsOpen(1, 1, WiredUITestSupport.base("wf_cnd_ui_is_open"), "", 0, 0);
        WiredConditionUINotOpen notOpen =
                new WiredConditionUINotOpen(2, 1, WiredUITestSupport.base("wf_cnd_ui_not_open"), "", 0, 0);
        isOpen.saveData(this.settings("", new int[] {10}, 0));
        notOpen.saveData(this.settings("", new int[] {10}, 0));
        assertEquals(WiredConditionUIIsOpen.CODE, this.legacyCode(isOpen));
        assertEquals(WiredConditionUINotOpen.CODE, this.legacyCode(notOpen));

        WiredContext ctx = mock(WiredContext.class);
        when(ctx.room()).thenReturn(this.world.room);
        RoomUnit unitOne = one.getRoomUnit();
        RoomUnit unitTwo = two.getRoomUnit();
        try (MockedStatic<WiredSourceUtil> sources = mockStatic(WiredSourceUtil.class)) {
            sources.when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                    .thenReturn(List.of(unitOne));
            assertFalse(isOpen.evaluate(ctx), "only a window of the same group is open");
            assertTrue(notOpen.evaluate(ctx));

            isOpen.saveData(this.settings("", new int[] {10}, 1));
            notOpen.saveData(this.settings("", new int[] {10}, 1));
            assertTrue(isOpen.evaluate(ctx), "the group counts with the option");
            assertFalse(notOpen.evaluate(ctx));

            // All users (the default quantifier) versus any user.
            sources.when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                    .thenReturn(List.of(unitOne, unitTwo));
            assertFalse(isOpen.evaluate(ctx));
            WiredSettings any = this.settings("", new int[] {10}, 1);
            any.setQuantifierCode(1);
            isOpen.saveData(any);
            assertTrue(isOpen.evaluate(ctx));
            assertEquals(1, isOpen.officialQuantifierCode());

            WiredUISupport.closeWindows(this.world.room, List.of(one), List.of(window), true);
            assertFalse(isOpen.evaluate(ctx));
        }
    }

    @Test
    void uiConditionsAreFalseWithoutUsersAndSkipBots() {
        InteractionWiredUI window = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "1"));
        User player = this.world.user(1);
        User clientless = this.world.user(2);
        when(clientless.getClient()).thenReturn(null);
        RoomUnit bot = mock(RoomUnit.class);
        RoomUnit playerUnit = player.getRoomUnit();
        RoomUnit clientlessUnit = clientless.getRoomUnit();
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(window), false);

        WiredContext ctx = mock(WiredContext.class);
        when(ctx.room()).thenReturn(this.world.room);
        try (MockedStatic<WiredSourceUtil> sources = mockStatic(WiredSourceUtil.class)) {
            for (int quantifier : new int[] {0, 1}) {
                WiredConditionUIIsOpen isOpen =
                        new WiredConditionUIIsOpen(1, 1, WiredUITestSupport.base("wf_cnd_ui_is_open"), "", 0, 0);
                WiredConditionUINotOpen notOpen =
                        new WiredConditionUINotOpen(2, 1, WiredUITestSupport.base("wf_cnd_ui_not_open"), "", 0, 0);
                WiredSettings settings = this.settings("", new int[] {10}, 0);
                settings.setQuantifierCode(quantifier);
                isOpen.saveData(settings);
                notOpen.saveData(settings);

                for (List<RoomUnit> nobody : List.of(List.<RoomUnit>of(), List.of(bot), List.of(clientlessUnit))) {
                    sources.when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                            .thenReturn(nobody);
                    assertFalse(isOpen.evaluate(ctx), "no users: false (" + quantifier + ")");
                    assertFalse(notOpen.evaluate(ctx), "no users: false for the not twin too (" + quantifier + ")");
                }

                // Bots and players without a client are not counted against "all users".
                sources.when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                        .thenReturn(List.of(bot, playerUnit, clientlessUnit));
                assertTrue(isOpen.evaluate(ctx));
                assertFalse(notOpen.evaluate(ctx));
            }
        }
    }

    // ==================== Actions ====================

    @Test
    void openAndCloseActionsWorkOnTheTargetUsers() throws Exception {
        InteractionWiredUI first = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "g", "1"));
        this.world.furni(11, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "g", "2"));
        User player = this.world.user(1);
        WiredContext ctx = mock(WiredContext.class);
        when(ctx.room()).thenReturn(this.world.room);

        WiredEffectOpenUI open = new WiredEffectOpenUI(1, 1, WiredUITestSupport.base("wf_act_open_ui"), "", 0, 0);
        WiredEffectOpenUI replace = new WiredEffectOpenUI(2, 1, WiredUITestSupport.base("wf_act_open_ui"), "", 0, 0);
        WiredEffectCloseUI close = new WiredEffectCloseUI(3, 1, WiredUITestSupport.base("wf_act_close_ui"), "", 0, 0);
        open.saveData(this.settings("", new int[] {10}, 0), null);
        replace.saveData(this.settings("", new int[] {11}, 1), null);
        close.saveData(this.settings("", new int[] {10}, 1), null);
        assertEquals(67, WiredActionCodes.official(this.legacyCode(open)));
        assertEquals(68, WiredActionCodes.official(this.legacyCode(close)));

        RoomUnit unit = player.getRoomUnit();
        try (MockedStatic<WiredSourceUtil> sources = mockStatic(WiredSourceUtil.class)) {
            sources.when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                    .thenReturn(List.of(unit));
            open.execute(ctx);
            open.execute(ctx);
            replace.execute(ctx);
            close.execute(ctx);
        }
        assertEquals(List.of("1:1271(10)", "1:1873(10)", "1:1271(11)", "1:1873(11)"), this.world.log);
        assertFalse(WiredUISupport.isOpen(this.world.room, player, List.of(first), true));
    }

    @Test
    void actionsCheckPicksAndDelay() throws Exception {
        WiredEffectOpenUI open = new WiredEffectOpenUI(1, 1, WiredUITestSupport.base("wf_act_open_ui"), "", 0, 0);
        assertThrows(WiredSaveRefusedException.class, () -> open.saveData(this.settings("", new int[0], 1), null));
        this.world.furni(10, "wf_ui_notification", null);
        WiredSettings late = this.settings("", new int[] {10}, 1);
        late.setDelay(100_000);
        assertThrows(WiredSaveException.class, () -> open.saveData(late, null));

        WiredSettings fine = this.settings("", new int[] {10}, 1);
        fine.setDelay(3);
        assertTrue(open.saveData(fine, null));
        WiredEffectOpenUI loaded = new WiredEffectOpenUI(1, 1, WiredUITestSupport.base("wf_act_open_ui"), "", 0, 0);
        loaded.loadWiredData(row(open.getWiredData()), this.world.room);
        assertEquals(3, loaded.getDelay());
        assertEquals(List.of(10), loaded.getPicks());
        assertEquals(open.getWiredData(), loaded.getWiredData());
    }
}
