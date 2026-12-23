package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wiredui.WiredTriggerUIInput;
import polaris.messages.ClientMessage;
import polaris.messages.outgoing.wired.WiredEnvironmentComposer;

class WiredUIEnvironmentPacketTest {

    private record Environment(boolean clickUser, List<String> achievements, List<String> listened, boolean customUI) {}

    private static Environment read(WiredUITestSupport world) {
        ClientMessage body = WiredUITestSupport.read(new WiredEnvironmentComposer(world.room).compose());
        try {
            boolean clickUser = body.readBoolean();
            List<String> achievements = new ArrayList<>();
            for (int i = body.readInt(); i > 0; i--) achievements.add(body.readString());
            List<String> listened = new ArrayList<>();
            for (int i = body.readInt(); i > 0; i--) listened.add(body.readString());
            boolean customUI = body.readBoolean();
            assertFalse(body.readBoolean(), "no furni context menu in these rooms");
            assertEquals(0, body.bytesAvailable(), "the flags are the packet's tail");
            return new Environment(clickUser, achievements, listened, customUI);
        } finally {
            body.release();
        }
    }

    @Test
    void aRoomWithoutWiredUIEndsWithAnEmptyListAndFalse() {
        Environment environment = read(new WiredUITestSupport());
        assertEquals(List.of(), environment.listened());
        assertFalse(environment.customUI());
    }

    @Test
    void theListenedInputsAndTheSafetyFlagFollowTheAchievements() {
        WiredUITestSupport world = new WiredUITestSupport();
        world.furni(10, "wf_ui_confirmation", null);
        world.furni(11, "wf_ui_keyboard", WiredUITestSupport.keyboard("", 38));
        WiredTriggerUIInput trigger =
                new WiredTriggerUIInput(1, 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);
        WiredSettings settings =
                new WiredSettings(new int[0], "confirmation.primary\tkeyboard.key_up", new int[] {10}, 0);
        settings.setRoom(world.room);
        trigger.saveData(settings);
        world.triggers.add(trigger);

        Environment environment = read(world);
        assertEquals(List.of(), environment.achievements());
        assertEquals(List.of("confirmation.primary", "keyboard.key_up"), environment.listened());
        assertTrue(environment.customUI());
    }

    @Test
    void theTriggerEditorOffersItsOwnInputsEvenWithoutARoom() {
        WiredTriggerUIInput trigger =
                new WiredTriggerUIInput(1, 1, WiredUITestSupport.base("wf_trg_ui_input"), "", 0, 0);
        WiredSettings settings = new WiredSettings(new int[0], "warning.close", new int[] {10}, 0);
        trigger.saveData(settings);
        assertEquals(List.of("warning.close"), WiredUISupport.triggerInputOptions(trigger));
        assertEquals(null, WiredUISupport.triggerInputOptions(new Object()));
    }
}
