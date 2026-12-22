package polaris.hotel.livecam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.Outgoing;

class LivecamChatTest {

    /** A chat packet in the RoomChatMessage layout. */
    static ServerMessage chat(int header, String text) {
        ServerMessage message = new ServerMessage(header);
        message.appendInt(5);
        message.appendString(text);
        message.appendInt(2);
        message.appendInt(17);
        message.appendInt(0);
        message.appendString("#ff0000");
        message.appendInt(text.length());
        for (String field : new String[] {"[VIP]", "#00ff00", "", "", "", "", "prefix,name"}) {
            message.appendString(field);
        }
        message.appendInt(-1);
        message.appendBoolean(false);
        message.appendInt(-1);
        return message;
    }

    record Read(int unit, String text, int emotion, int bubble, String colour, int length, String prefix, int last) {}

    static Read read(ServerMessage message) {
        ByteBuf frame = message.get();
        try {
            frame.skipBytes(6);
            int unit = frame.readInt();
            String text = string(frame);
            int emotion = frame.readInt();
            int bubble = frame.readInt();
            frame.readInt();
            String colour = string(frame);
            int length = frame.readInt();
            String prefix = string(frame);
            for (int i = 0; i < 6; i++) {
                string(frame);
            }
            frame.readInt();
            frame.readBoolean();
            int last = frame.readInt();
            assertEquals(0, frame.readableBytes());
            return new Read(unit, text, emotion, bubble, colour, length, prefix, last);
        } finally {
            frame.release();
        }
    }

    private static String string(ByteBuf frame) {
        byte[] bytes = new byte[frame.readUnsignedShort()];
        frame.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    @Test
    void talkAndShoutKeepEverythingButTheText() {
        for (int header : new int[] {Outgoing.RoomUserTalkComposer, Outgoing.RoomUserShoutComposer}) {
            ServerMessage copy = LivecamChat.scramble(chat(header, "meet me in room 1234, secret code ABC?"));

            assertNotNull(copy);
            assertEquals(header, copy.getHeader());
            Read read = read(copy);
            assertEquals(5, read.unit());
            assertEquals(2, read.emotion());
            assertEquals(17, read.bubble());
            assertEquals("#ff0000", read.colour());
            assertEquals("[VIP]", read.prefix(), "the name prefix stays: names are shown");
            assertEquals(-1, read.last());
            assertEquals(read.text().length(), read.length());
            assertTrue(read.text().endsWith("?"));
            assertFalse(read.text().contains("1234")
                    || read.text().contains("secret")
                    || read.text().contains("ABC"));
        }
    }

    @Test
    void whispersAndOtherPacketsAreNeverPassedOn() {
        assertNull(LivecamChat.scramble(chat(Outgoing.RoomUserWhisperComposer, "psst")));
        assertTrue(LivecamChat.isChat(Outgoing.RoomUserWhisperComposer));
        assertFalse(LivecamChat.isChat(Outgoing.RoomUserTypingComposer));
        assertNull(LivecamChat.scramble(null));

        ServerMessage truncated = new ServerMessage(Outgoing.RoomUserTalkComposer);
        truncated.appendInt(5);
        assertNull(LivecamChat.scramble(truncated), "a packet that cannot be read is dropped");
    }
}
