package polaris.hotel.messenger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.messages.outgoing.friends.MessengerMessageAckComposer;

class FilteredConsoleLineTest {
    private static String text(ByteBuf buffer) {
        byte[] bytes = new byte[buffer.readShort()];
        buffer.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    @Test
    void theSenderIsToldWhatTheFilterMadeOfIt() {
        ByteBuf buffer = MessengerMessageAckComposer.filtered(1, 2, "Test1", "Test2")
                .compose()
                .get();
        buffer.skipBytes(6);

        assertEquals(0, buffer.readInt(), "no confirmation number, so an older client ignores it");
        assertEquals(0, buffer.readInt());
        assertEquals(0, buffer.readInt());
        assertTrue(buffer.readInt() > 0);
        assertEquals(2, buffer.readInt());
        assertEquals("Test1", text(buffer));
        assertEquals("Test2", text(buffer));
    }

    @Test
    void theConsoleSendsItOnlyWhenTheTextChanged() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/messenger/MessengerBuddy.java"));

        assertTrue(source.contains("!chatMessage.getMessage().equals(message)"));
        assertTrue(source.contains("MessengerMessageAckComposer.filtered("));
    }
}
