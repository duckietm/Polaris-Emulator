package polaris.hotel.wired.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.messages.ServerMessage;

class WiredDefinitionWireUIInputContextTest {

    private static byte[] write(WiredDefinitionWire.Definition definition) {
        ServerMessage out = new ServerMessage(1);
        WiredDefinitionWire.writeOfficial(definition, WiredDefinitionWire.Holder.TRIGGER, out);
        ByteBuf buffer = out.get();
        try {
            buffer.skipBytes(6);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    @Test
    void uiInputOptionsGoOutAsContextEntryTen() {
        WiredDefinitionWire.Definition plain = new WiredDefinitionWire.Definition();
        plain.code = 33;
        byte[] without = write(plain);

        WiredDefinitionWire.Definition withOptions = new WiredDefinitionWire.Definition();
        withOptions.code = 33;
        withOptions.uiInputOptions = List.of("warning.primary", "cutscene.q.1");
        byte[] with = write(withOptions);

        // Without: ... int 0 (no context), int 0 (no default int params).
        int prefix = without.length - 8;
        assertArrayEquals(Arrays.copyOf(without, prefix), Arrays.copyOf(with, prefix));

        ServerMessage expected = new ServerMessage(1);
        expected.appendInt(1);
        expected.appendInt(WiredDefinitionWire.UI_INPUT_OPTIONS_CONTEXT);
        expected.appendInt(2);
        expected.appendString("warning.primary");
        expected.appendString("cutscene.q.1");
        expected.appendInt(0);
        ByteBuf buffer = expected.get();
        try {
            buffer.skipBytes(6);
            byte[] tail = new byte[buffer.readableBytes()];
            buffer.readBytes(tail);
            assertArrayEquals(tail, Arrays.copyOfRange(with, prefix, with.length));
            assertEquals(10, WiredDefinitionWire.UI_INPUT_OPTIONS_CONTEXT);
        } finally {
            buffer.release();
        }
    }
}
