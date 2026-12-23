package polaris.hotel.items.interactions.wired.triggers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static polaris.hotel.items.interactions.wired.triggers.WiredTriggerTestSupport.boxBase;
import static polaris.hotel.items.interactions.wired.triggers.WiredTriggerTestSupport.room;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatType;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.core.WiredEvent;

/** Wired hears that somebody whispered, never what: only the box that takes every line fires for it. */
class WiredTriggerUserSaysKeywordWhisperTest {
    private final Room room = room(1);

    @Test
    void onlyTheBoxThatTakesEveryLineFiresForAWhisper() {
        assertTrue(this.trigger(2, "").matches(null, this.said("", RoomChatType.WHISPER)));
        assertFalse(this.trigger(0, "hello").matches(null, this.said("", RoomChatType.WHISPER)));
        assertFalse(this.trigger(1, "hello").matches(null, this.said("", RoomChatType.WHISPER)));
        assertTrue(this.trigger(0, "hello").matches(null, this.said("hello", RoomChatType.TALK)));
    }

    private WiredTriggerUserSaysKeyword trigger(int mode, String key) {
        WiredTriggerUserSaysKeyword trigger = new WiredTriggerUserSaysKeyword(1, 1, boxBase(), "", 0, 0);
        trigger.saveData(new WiredSettings(new int[] {0, mode, 0}, key, new int[0], 0));
        org.junit.jupiter.api.Assertions.assertEquals(mode, trigger.getMatchMode());
        return trigger;
    }

    private WiredEvent said(String text, RoomChatType type) {
        return WiredEvent.builder(WiredEvent.Type.USER_SAYS, this.room)
                .actor(mock(RoomUnit.class))
                .text(text)
                .chatType(type.ordinal())
                .build();
    }
}
