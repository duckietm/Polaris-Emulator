package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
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
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wiredui.InteractionWiredUI;
import polaris.hotel.items.interactions.wiredui.WiredTriggerUIClosed;
import polaris.hotel.items.interactions.wiredui.WiredTriggerUIInput;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.rooms.RoomWiredDisableSupport;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;

class WiredUISupportTest {
    private WiredUITestSupport world;
    private MockedStatic<WiredManager> wired;
    private final List<WiredEvent> events = new ArrayList<>();

    @BeforeEach
    void setUp() {
        this.world = new WiredUITestSupport();
        this.wired = mockStatic(WiredManager.class);
        this.wired.when(() -> WiredManager.handleEvent(any(WiredEvent.class))).thenAnswer(call -> {
            WiredEvent event = call.getArgument(0);
            this.events.add(event);
            this.world.log.add("event:" + event.getText().orElse(""));
            return true;
        });
    }

    @AfterEach
    void tearDown() {
        this.wired.close();
        WiredUISupport.drop(this.world.room);
    }

    private WiredTriggerUIInput listening(String... identifiers) {
        WiredTriggerUIInput trigger = new WiredTriggerUIInput(
                500 + this.world.triggers.size(), 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);
        WiredSettings settings = new WiredSettings(new int[0], String.join("\t", identifiers), new int[] {10}, 0);
        settings.setRoom(this.world.room);
        trigger.saveData(settings);
        this.world.triggers.add(trigger);
        return trigger;
    }

    // ==================== Configuration ====================

    @Test
    void configurationIsSentToEditorsOnly() {
        this.world.furni(10, "wf_ui_notification", null);
        User editor = this.world.user(1);
        WiredUISupport.sendConfiguration(this.world.room, editor, 10);
        assertEquals(List.of("1:9486(10)"), this.world.log);

        User visitor = this.world.user(2);
        when(this.world.room.canInspectWired(visitor)).thenReturn(false);
        WiredUISupport.sendConfiguration(this.world.room, visitor, 10);
        assertEquals(1, this.world.log.size());
    }

    @Test
    void aValidSaveIsStoredAndAnswered() {
        InteractionWiredUI furni = this.world.furni(10, "wf_ui_confirmation", null);
        User editor = this.world.user(1);
        WiredUIData sent = WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "quiz", "Ready?");
        sent.furniId = 10;

        assertEquals(0, WiredUISupport.updateConfiguration(this.world.room, editor, sent));
        assertEquals(List.of("1:3596(10,0)"), this.world.log);
        assertEquals("Ready?", furni.configuration().current(10).body());
        assertEquals("quiz", furni.configuration().current(10).windowGroup());
    }

    @Test
    void saveRefusals() {
        InteractionWiredUI furni = this.world.furni(10, "wf_ui_cutscene_options", null);
        this.world.furni(11, "wf_ui_cutscene_options", WiredUITestSupport.cutscene("quiz", new WiredUIOption("", "A")));
        User editor = this.world.user(1);

        WiredUIData gone = WiredUITestSupport.cutscene("other", new WiredUIOption("", "A"));
        gone.furniId = 99;
        assertEquals(WiredUIValidator.FURNI_GONE, WiredUISupport.updateConfiguration(this.world.room, editor, gone));

        WiredUIData taken = WiredUITestSupport.cutscene("quiz", new WiredUIOption("", "A"));
        taken.furniId = 10;
        assertEquals(
                WiredUIValidator.IDENTIFIER_TAKEN, WiredUISupport.updateConfiguration(this.world.room, editor, taken));

        WiredUIData mismatch = WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "x");
        mismatch.furniId = 10;
        assertEquals(
                WiredUIValidator.TYPE_MISMATCH, WiredUISupport.updateConfiguration(this.world.room, editor, mismatch));

        WiredUIData own = WiredUITestSupport.cutscene("mine", new WiredUIOption("", "A"));
        own.furniId = 10;
        try (MockedStatic<RoomWiredDisableSupport> disabled = mockStatic(RoomWiredDisableSupport.class)) {
            disabled.when(() -> RoomWiredDisableSupport.isWiredDisabled(this.world.room))
                    .thenReturn(true);
            assertEquals(
                    WiredUIValidator.WIRED_DISABLED, WiredUISupport.updateConfiguration(this.world.room, editor, own));
        }

        when(this.world.room.canModifyWired(editor)).thenReturn(false);
        assertEquals(WiredUIValidator.NO_PERMISSION, WiredUISupport.updateConfiguration(this.world.room, editor, own));

        assertEquals(
                List.of("1:3596(99,7)", "1:3596(10,24)", "1:3596(10,1)", "1:3596(10,9)", "1:3596(10,6)"),
                this.world.log);
        assertEquals("", furni.configuration().current(10).identifier(), "nothing refused was stored");
    }

    // ==================== Inputs ====================

    @Test
    void aListenedButtonClosesTheWindowAndFiresInputThenClosed() {
        InteractionWiredUI furni = this.world.furni(
                10, "wf_ui_confirmation", WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "", "Sure?"));
        User player = this.world.user(1);
        WiredTriggerUIInput input = this.listening("confirmation.primary");
        WiredTriggerUIClosed closed =
                new WiredTriggerUIClosed(600, 1, WiredUITestSupport.base("wf_trg_ui_closed"), "", 0, 0);
        WiredSettings settings = new WiredSettings(new int[0], "", new int[] {10}, 0);
        closed.saveData(settings);

        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        this.world.log.clear();
        WiredUISupport.handleInput(this.world.room, player, 10, 7, "primary", "v");

        assertEquals(
                List.of("1:3271(10,7,primary,0,v)", "1:1873(10)", "event:confirmation.primary", "event:ui_closed"),
                this.world.log);
        assertFalse(WiredUISupport.isOpen(this.world.room, player, List.of(furni), false));

        // Each trigger answers to its own event only, and only for its picks.
        assertTrue(input.matches(input, this.events.get(0)));
        assertFalse(input.matches(input, this.events.get(1)));
        assertFalse(closed.matches(closed, this.events.get(0)));
        assertTrue(closed.matches(closed, this.events.get(1)));
        assertEquals(furni, this.events.get(0).getSourceItem().orElse(null));
        assertEquals(player.getRoomUnit(), this.events.get(0).getActor().orElse(null));
    }

    @Test
    void anUnlistedInputIsNotClosedByTheServer() {
        InteractionWiredUI furni = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "Hi"));
        User player = this.world.user(1);
        this.listening("notification.primary");
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        this.world.log.clear();

        WiredUISupport.handleInput(this.world.room, player, 10, 1, "close", "");
        assertEquals(List.of("1:3271(10,1,close,0,)", "event:notification.close", "event:ui_closed"), this.world.log);
    }

    @Test
    void inputsOfAWindowThatIsNotOpenOrUnknownAreRefused() {
        InteractionWiredUI furni = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "Hi"));
        User player = this.world.user(1);
        User other = this.world.user(2);

        WiredUISupport.handleInput(this.world.room, player, 10, 1, "primary", "");
        WiredUISupport.openWindows(this.world.room, List.of(other), List.of(furni), false);
        WiredUISupport.handleInput(this.world.room, player, 10, 2, "primary", "");
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        WiredUISupport.handleInput(this.world.room, player, 10, 3, "secondary", "");
        WiredUISupport.handleInput(this.world.room, player, 77, 4, "primary", "");

        assertEquals(
                List.of(
                        "1:3271(10,1,primary,1,)",
                        "2:1271(10)",
                        "1:3271(10,2,primary,1,)",
                        "1:1271(10)",
                        "1:3271(10,3,secondary,1,)",
                        "1:3271(77,4,primary,1,)"),
                this.world.log);
        assertTrue(
                WiredUISupport.isOpen(this.world.room, player, List.of(furni), false), "a refused input keeps it open");
        assertTrue(this.events.isEmpty());
    }

    @Test
    void aCutsceneOptionEndsTheWindow() {
        InteractionWiredUI furni = this.world.furni(
                10,
                "wf_ui_cutscene_options",
                WiredUITestSupport.cutscene("quiz", new WiredUIOption("yes", "Yes"), new WiredUIOption("", "No")));
        User player = this.world.user(1);
        this.listening("cutscene.quiz.2");
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        this.world.log.clear();

        WiredUISupport.handleInput(this.world.room, player, 10, 9, "2", "");
        assertEquals(
                List.of("1:3271(10,9,2,0,)", "1:1873(10)", "event:cutscene.quiz.2", "event:ui_closed"), this.world.log);
    }

    @Test
    void keyboardInputsAreNeverAnsweredNeverCloseAndAreLimited() {
        InteractionWiredUI furni = this.world.furni(10, "wf_ui_keyboard", WiredUITestSupport.keyboard("", 87, 38, 32));
        User player = this.world.user(1);
        this.listening("keyboard.key_up");

        WiredUISupport.handleInput(this.world.room, player, 10, 1, "key_up", "", 0);
        assertTrue(this.world.log.isEmpty(), "a closed keyboard drops its keys");

        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        this.world.log.clear();
        WiredUISupport.handleInput(this.world.room, player, 10, 2, "key_w", "", 0);
        assertTrue(this.world.log.isEmpty(), "W is sent as the up arrow while WASD is bound");

        for (int i = 0; i < WiredUIWindows.INPUTS_PER_WINDOW; i++) {
            WiredUISupport.handleInput(this.world.room, player, 10, 3 + i, "key_up", "", 10 + i);
        }
        assertEquals(WiredUIWindows.INPUTS_PER_WINDOW - 2, this.events.size(), "the dropped keys counted");
        WiredUISupport.handleInput(this.world.room, player, 10, 50, "key_up", "", 500);
        assertEquals(WiredUIWindows.INPUTS_PER_WINDOW - 2, this.events.size());
        WiredUISupport.handleInput(this.world.room, player, 10, 51, "key_space", "", 1_000);
        assertEquals(WiredUIWindows.INPUTS_PER_WINDOW - 1, this.events.size());

        assertTrue(this.world.log.stream().allMatch(line -> line.startsWith("event:")), "no packet answers a key");
        assertTrue(WiredUISupport.isOpen(this.world.room, player, List.of(furni), false));
        assertEquals("keyboard.key_space", this.events.getLast().getText().orElse(null));
    }

    @Test
    void theClosePacketIsTheCloseInput() {
        InteractionWiredUI furni =
                this.world.furni(10, "wf_ui_warning", WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Hi"));
        User player = this.world.user(1);
        this.listening("warning.close");
        WiredUISupport.handleClose(this.world.room, player, 10);
        assertTrue(this.world.log.isEmpty());

        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        this.world.log.clear();
        WiredUISupport.handleClose(this.world.room, player, 10);
        assertEquals(List.of("1:1873(10)", "event:warning.close", "event:ui_closed"), this.world.log);
    }

    // ==================== Actions and conditions ====================

    @Test
    void openingRespectsWindowGroups() {
        InteractionWiredUI first = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "quiz", "1"));
        InteractionWiredUI second = this.world.furni(
                11, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "quiz", "2"));
        User player = this.world.user(1);

        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(first), false);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(second), false);
        assertEquals(List.of("1:1271(10)"), this.world.log, "the group already has a window");

        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(second), true);
        assertEquals(List.of("1:1271(10)", "1:1873(10)", "1:1271(11)"), this.world.log);
        assertFalse(WiredUISupport.isOpen(this.world.room, player, List.of(first), false));
        assertTrue(WiredUISupport.isOpen(this.world.room, player, List.of(first), true), "same group counts");
        assertTrue(this.events.isEmpty(), "wired opens and closes fire nothing");
    }

    @Test
    void closingByFurniOrGroup() {
        InteractionWiredUI first = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "a", "1"));
        InteractionWiredUI sameGroup = this.world.furni(11, "wf_ui_keyboard", WiredUITestSupport.keyboard("a", 32));
        User player = this.world.user(1);
        // Only the keyboard is open; the picked notification shares its group.
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(sameGroup), false);
        this.world.log.clear();

        WiredUISupport.closeWindows(this.world.room, List.of(player), List.of(first), false);
        assertTrue(this.world.log.isEmpty(), "only the picked window closes without the option");
        WiredUISupport.closeWindows(this.world.room, List.of(player), List.of(first), true);
        assertEquals(List.of("1:1873(11)"), this.world.log);
        assertTrue(this.events.isEmpty());
    }

    @Test
    void pickedUpFurniCloseTheirWindowsAndLeavingForgets() {
        InteractionWiredUI furni = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "1"));
        User one = this.world.user(1);
        User two = this.world.user(2);
        WiredUISupport.openWindows(this.world.room, List.of(one, two), List.of(furni), false);
        WiredUISupport.userLeft(this.world.room, 2);
        this.world.log.clear();

        WiredUISupport.itemRemoved(this.world.room, furni);
        assertEquals(List.of("1:1873(10)"), this.world.log);
        assertFalse(WiredUISupport.isOpen(this.world.room, one, List.of(furni), false));
    }

    // ==================== Environment ====================

    @Test
    void environmentFlags() {
        assertFalse(WiredUISupport.hasCustomInputUI(this.world.room));
        this.world.furni(10, "wf_ui_keyboard", WiredUITestSupport.keyboard("", 32, 65));
        this.world.furni(11, "wf_ui_cutscene_options", WiredUITestSupport.cutscene("q", new WiredUIOption("", "A")));
        this.listening("keyboard.key_space", "cutscene.q.1");
        this.listening("cutscene.q.1");
        assertEquals(
                WiredUISupport.INPUTS_INVALID,
                org.junit.jupiter.api.Assertions.assertThrows(
                                polaris.hotel.items.interactions.wired.WiredSaveRefusedException.class,
                                () -> this.listening("warning.close"))
                        .getMessage(),
                "no window offers it");

        assertTrue(WiredUISupport.hasCustomInputUI(this.world.room));
        assertEquals(List.of("keyboard.key_space", "cutscene.q.1"), WiredUISupport.listenedInputs(this.world.room));
        assertEquals(
                List.of("keyboard.key_space", "cutscene.q.1"),
                WiredUISupport.inputOptions(this.world.room),
                "a stored A is no input while WASD is bound");
    }

    @Test
    void picksMustBeWiredUIFurni() {
        this.world.furni(10, "wf_ui_keyboard", null);
        UserItem other = mock(UserItem.class);
        when(other.getId()).thenReturn(20);
        this.world.add(other);

        assertEquals(WiredUISupport.REQUIRE_UI_FURNITURE, WiredUISupport.pickRefusal(this.world.room, new int[0]));
        assertEquals(
                WiredUISupport.REQUIRE_UI_FURNITURE, WiredUISupport.pickRefusal(this.world.room, new int[] {10, 20}));
        assertEquals(null, WiredUISupport.pickRefusal(this.world.room, new int[] {10, 99}));
    }

    // ==================== Follow-up fixes ====================

    @Test
    void savedTextsGoThroughTheWordFilterLineByLine() {
        InteractionWiredUI dialog = this.world.furni(10, "wf_ui_warning", null);
        InteractionWiredUI cutscene = this.world.furni(11, "wf_ui_cutscene_options", null);
        User editor = this.world.user(1);
        WordFilter filter = mock(WordFilter.class);
        when(filter.filter(anyString(), isNull()))
                .thenAnswer(call -> call.<String>getArgument(0).replace("bad", "bobba"));
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getWordFilter()).thenReturn(filter);

        WiredUIData warning = WiredUITestSupport.dialog(WiredUIType.WARNING, "bad", "fine\nbad words");
        warning.furniId = 10;
        warning.title = "bad title";
        warning.primaryLabel = "bad";
        warning.secondaryLabel = "so bad";
        WiredUIData options = WiredUITestSupport.cutscene("bad", new WiredUIOption("bad", "a bad option"));
        options.furniId = 11;
        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::gameEnvironment).thenReturn(environment);
            assertEquals(0, WiredUISupport.updateConfiguration(this.world.room, editor, warning));
            assertEquals(0, WiredUISupport.updateConfiguration(this.world.room, editor, options));
        }

        WiredUIData storedDialog = dialog.configuration().current(10);
        assertEquals("bobba title", storedDialog.title());
        assertEquals("fine\nbobba words", storedDialog.body());
        assertEquals("bobba", storedDialog.primaryLabel());
        assertEquals("so bobba", storedDialog.secondaryLabel());
        assertEquals("bad", storedDialog.windowGroup(), "the group is a name, not text");
        WiredUIData storedCutscene = cutscene.configuration().current(11);
        assertEquals("bad", storedCutscene.identifier(), "ids are names, not text");
        assertEquals(List.of(new WiredUIOption("bad", "a bobba option")), storedCutscene.options());
        verify(filter, never()).filter("fine\nbad words", null);
    }

    @Test
    void inputsAreCheckedAgainstTheWindowAsItWasShown() {
        WiredUIData twoButtons = WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Hi");
        InteractionWiredUI warning = this.world.furni(10, "wf_ui_warning", twoButtons);
        InteractionWiredUI cutscene = this.world.furni(
                11, "wf_ui_cutscene_options", WiredUITestSupport.cutscene("quiz", new WiredUIOption("yes", "Y")));
        User player = this.world.user(1);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(warning, cutscene), false);

        WiredUIData oneButton = WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Hi");
        oneButton.hasSecondary = false;
        warning.configuration().replace(oneButton, 10, false);
        cutscene.configuration().replace(WiredUITestSupport.cutscene("other", new WiredUIOption("no", "N")), 11, false);
        this.world.log.clear();

        WiredUISupport.handleInput(this.world.room, player, 10, 1, "secondary", "");
        WiredUISupport.handleInput(this.world.room, player, 11, 2, "yes", "");
        assertEquals(
                List.of(
                        "1:3271(10,1,secondary,0,)",
                        "event:warning.secondary",
                        "event:ui_closed",
                        "1:3271(11,2,yes,0,)",
                        "event:cutscene.quiz.yes",
                        "event:ui_closed"),
                this.world.log);
    }

    @Test
    void closingTheGroupUsesTheGroupTheWindowWasShownWith() {
        InteractionWiredUI shown = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "a", "1"));
        InteractionWiredUI keys = this.world.furni(11, "wf_ui_keyboard", WiredUITestSupport.keyboard("b", 32));
        InteractionWiredUI closedOne = this.world.furni(
                12, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "b", "2"));
        User player = this.world.user(1);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(shown, keys), false);
        shown.configuration().replace(WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "b", "1"), 10, false);
        this.world.log.clear();

        WiredUISupport.closeWindows(this.world.room, List.of(player), List.of(shown), true);
        assertEquals(List.of("1:1873(10)"), this.world.log, "the open window was in group a");
        WiredUISupport.closeWindows(this.world.room, List.of(player), List.of(closedOne), true);
        assertEquals(List.of("1:1873(10)", "1:1873(11)"), this.world.log, "not open: its stored group");
    }

    @Test
    void anEmptyDialogBodyIsSaved() {
        InteractionWiredUI furni = this.world.furni(10, "wf_ui_notification", null);
        WiredUIData sent = WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "");
        sent.furniId = 10;
        assertEquals(0, WiredUISupport.updateConfiguration(this.world.room, this.world.user(1), sent));
        assertEquals("Title", furni.configuration().current(10).title());
    }

    @Test
    void openUIShowsNoCutsceneWithoutIdentifierOrOptions() {
        InteractionWiredUI unnamed = this.world.furni(10, "wf_ui_cutscene_options", null);
        InteractionWiredUI empty = this.world.furni(11, "wf_ui_cutscene_options", WiredUITestSupport.cutscene("quiz"));
        InteractionWiredUI ready = this.world.furni(
                12, "wf_ui_cutscene_options", WiredUITestSupport.cutscene("ready", new WiredUIOption("", "Go")));
        User player = this.world.user(1);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(unnamed, empty, ready), false);
        assertEquals(List.of("1:1271(12)"), this.world.log);
        assertFalse(WiredUISupport.isOpen(this.world.room, player, List.of(unnamed, empty), false));
    }

    @Test
    void oneOpenUIShowsOneWindowOfAGroup() {
        InteractionWiredUI first = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "quiz", "1"));
        InteractionWiredUI second = this.world.furni(
                11, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "quiz", "2"));
        InteractionWiredUI loose = this.world.furni(
                12, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "3"));
        User player = this.world.user(1);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(first, second, loose), true);
        assertEquals(List.of("1:1271(10)", "1:1271(12)"), this.world.log);

        // A later run still replaces the group's window.
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(second), true);
        assertEquals(List.of("1:1271(10)", "1:1271(12)", "1:1873(10)", "1:1271(11)"), this.world.log);
    }

    @Test
    void theInputLimitCountsEveryInputButAClosingOne() {
        InteractionWiredUI furni = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "Hi"));
        User player = this.world.user(1);
        for (int i = 0; i < WiredUIWindows.INPUTS_PER_WINDOW; i++) {
            WiredUISupport.handleInput(this.world.room, player, 10, i, "primary", "", 100);
        }
        assertEquals(WiredUIWindows.INPUTS_PER_WINDOW, this.world.log.size(), "refused, but answered");
        WiredUISupport.handleInput(this.world.room, player, 10, 50, "primary", "", 200);
        WiredUISupport.handleInput(this.world.room, player, 77, 51, "primary", "", 200);
        assertEquals(WiredUIWindows.INPUTS_PER_WINDOW, this.world.log.size(), "over the limit: no answer");

        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni), false);
        WiredUISupport.handleInput(this.world.room, player, 10, 52, "secondary", "", 300);
        WiredUISupport.handleInput(this.world.room, player, 10, 53, "primary", "", 300);
        assertEquals(
                List.of("1:1271(10)", "1:3271(10,53,primary,0,)", "event:notification.primary", "event:ui_closed"),
                this.world.log.subList(WiredUIWindows.INPUTS_PER_WINDOW, this.world.log.size()),
                "a refused input on an open dialog counts; the closing one always passes");

        WiredUISupport.handleInput(this.world.room, player, 10, 54, "primary", "", 1_100);
        assertEquals("1:3271(10,54,primary,1,)", this.world.log.getLast(), "a new second");
    }

    @Test
    void keyboardInputsCountTowardsTheSameLimit() {
        InteractionWiredUI keys = this.world.furni(11, "wf_ui_keyboard", WiredUITestSupport.keyboard("", 32));
        InteractionWiredUI dialog = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "Hi"));
        User player = this.world.user(1);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(keys), false);
        this.world.log.clear();
        for (int i = 0; i < WiredUIWindows.INPUTS_PER_WINDOW; i++) {
            WiredUISupport.handleInput(this.world.room, player, 11, i, i % 2 == 0 ? "key_space" : "key_q", "", 0);
        }
        assertEquals(WiredUIWindows.INPUTS_PER_WINDOW / 2, this.events.size());
        WiredUISupport.handleInput(this.world.room, player, 10, 99, "primary", "", 0);
        assertTrue(this.world.log.stream().allMatch(line -> line.startsWith("event:")), "the dialog got no answer");
        assertFalse(WiredUISupport.isOpen(this.world.room, player, List.of(dialog), false));
    }

    @Test
    void anInputAfterLeavingAndComingBackIsRefused() {
        InteractionWiredUI furni = this.world.furni(
                10, "wf_ui_notification", WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "", "Hi"));
        InteractionWiredUI keys = this.world.furni(11, "wf_ui_keyboard", WiredUITestSupport.keyboard("", 32));
        User player = this.world.user(1);
        WiredUISupport.openWindows(this.world.room, List.of(player), List.of(furni, keys), false);
        WiredUISupport.userLeft(this.world.room, 1);
        this.world.log.clear();

        // Back in the room: the windows of the last visit are gone.
        WiredUISupport.handleInput(this.world.room, player, 10, 1, "primary", "", 0);
        WiredUISupport.handleInput(this.world.room, player, 11, 2, "key_space", "", 0);
        WiredUISupport.handleClose(this.world.room, player, 10);
        assertEquals(List.of("1:3271(10,1,primary,1,)"), this.world.log);
        assertTrue(this.events.isEmpty());
    }
}
