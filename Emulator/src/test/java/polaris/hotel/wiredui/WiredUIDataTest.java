package polaris.hotel.wiredui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;

class WiredUIDataTest {

    private static WiredUIData roundTrip(WiredUIData data, int wireId) {
        ServerMessage message = new ServerMessage(9486);
        data.write(message, wireId);
        ClientMessage body = WiredUITestSupport.read(message);
        try {
            WiredUIData read = WiredUIData.read(body);
            assertEquals(0, body.bytesAvailable(), "the whole window is read back");
            return read;
        } finally {
            body.release();
        }
    }

    private static void assertSame(WiredUIData expected, WiredUIData actual) {
        assertEquals(expected.type(), actual.type());
        assertEquals(expected.windowGroup(), actual.windowGroup());
        assertEquals(expected.title(), actual.title());
        assertEquals(expected.body(), actual.body());
        assertEquals(expected.primaryLabel(), actual.primaryLabel());
        assertEquals(expected.secondaryLabel(), actual.secondaryLabel());
        assertEquals(expected.hasSecondary(), actual.hasSecondary());
        assertArrayEquals(expected.keys(), actual.keys());
        assertEquals(expected.bindWasd(), actual.bindWasd());
        assertEquals(expected.repeatTrigger(), actual.repeatTrigger());
        assertEquals(expected.identifier(), actual.identifier());
        assertEquals(expected.options(), actual.options());
    }

    @Test
    void notificationRoundTrips() {
        WiredUIData data = WiredUITestSupport.dialog(WiredUIType.NOTIFICATION, "intro", "Welcome!");
        WiredUIData read = roundTrip(data.normalized(), 42);
        assertEquals(42, read.furniId());
        assertSame(data.normalized(), read);
        assertFalse(read.hasSecondary());
    }

    @Test
    void warningRoundTripsWithAndWithoutSecondButton() {
        WiredUIData withSecond = WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Careful");
        assertSame(withSecond.normalized(), roundTrip(withSecond.normalized(), 1));
        assertTrue(roundTrip(withSecond.normalized(), 1).hasSecondary());

        WiredUIData single = WiredUITestSupport.dialog(WiredUIType.WARNING, "", "Careful");
        single.hasSecondary = false;
        WiredUIData read = roundTrip(single.normalized(), 1);
        assertFalse(read.hasSecondary());
        assertEquals("", read.secondaryLabel());
    }

    @Test
    void confirmationRoundTripsAlwaysWithTwoButtons() {
        WiredUIData data = WiredUITestSupport.dialog(WiredUIType.CONFIRMATION, "quiz", "Sure?");
        WiredUIData read = roundTrip(data.normalized(), 7);
        assertSame(data.normalized(), read);
        assertTrue(read.hasSecondary());
        assertEquals("No", read.secondaryLabel());
    }

    @Test
    void keyboardRoundTrips() {
        WiredUIData data = WiredUITestSupport.keyboard("pad", 37, 38, 65, 13);
        data.bindWasd = false;
        data.repeatTrigger = false;
        WiredUIData read = roundTrip(data.normalized(), 9);
        assertSame(data.normalized(), read);
        assertArrayEquals(new int[] {37, 38, 65, 13}, read.keys());
    }

    @Test
    void cutsceneRoundTripsWithoutGroup() {
        WiredUIData data = WiredUITestSupport.cutscene(
                "quiz", new WiredUIOption("yes", "Yes please"), new WiredUIOption("", "Maybe"));
        data.windowGroup = "ignored";
        WiredUIData read = roundTrip(data.normalized(), 3);
        assertSame(data.normalized(), read);
        assertEquals("", read.windowGroup());
        assertEquals(List.of(new WiredUIOption("yes", "Yes please"), new WiredUIOption("", "Maybe")), read.options());
    }

    @Test
    void defaultsAreWhatANewWindowShows() {
        WiredUIData data = WiredUIData.defaults(5, WiredUIType.KEYBOARD);
        assertArrayEquals(new int[] {37, 38, 39, 40, 32}, data.keys());
        assertTrue(data.bindWasd());
        assertTrue(data.repeatTrigger());
        assertEquals(List.of(new WiredUIOption("", "")), data.options());
        assertEquals("", data.title());
        assertFalse(WiredUIData.defaults(5, WiredUIType.WARNING).hasSecondary());
    }

    @Test
    void storedJsonRoundTripsAndKeepsTheFurniType() {
        WiredUIData data =
                WiredUITestSupport.cutscene("pick", new WiredUIOption("a", "A"), new WiredUIOption("b", "B"));
        String json = data.normalized().toJson();
        WiredUIData loaded = WiredUIData.fromJson(json, 11, WiredUIType.CUTSCENE);
        assertSame(data.normalized(), loaded);
        assertEquals(11, loaded.furniId());

        // A stored text never changes the furni's type.
        assertEquals(
                WiredUIType.KEYBOARD,
                WiredUIData.fromJson(json, 11, WiredUIType.KEYBOARD).type());
    }

    @Test
    void unreadableStoredDataIsANewWindow() {
        for (String stored : new String[] {null, "", "  ", "0", "{broken", "[]", "{\"keys\":\"x\"}"}) {
            WiredUIData loaded = WiredUIData.fromJson(stored, 1, WiredUIType.KEYBOARD);
            assertArrayEquals(WiredUIData.DEFAULT_KEYS, loaded.keys(), String.valueOf(stored));
        }
        WiredUIConfiguration configuration = WiredUIConfiguration.load("{broken", WiredUIType.NOTIFICATION);
        assertEquals("", configuration.current(1).body());
    }

    @Test
    void aPacketListingTooManyKeysIsMarkedOversized() {
        ServerMessage message = new ServerMessage(2196);
        message.appendInt(1);
        message.appendShort(WiredUIType.KEYBOARD);
        message.appendString("");
        message.appendString("");
        message.appendInt(WiredUIData.MAX_READ_ENTRIES + 1);
        ClientMessage body = WiredUITestSupport.read(message);
        try {
            assertTrue(WiredUIData.read(body).oversized);
        } finally {
            body.release();
        }
    }

    @Test
    void anUnknownTypeReadsOnlyTheHeader() {
        ClientMessage body = new ClientMessage(
                2196, Unpooled.buffer().writeInt(1).writeShort(4).writeShort(0).writeShort(0));
        try {
            WiredUIData read = WiredUIData.read(body);
            assertEquals(4, read.type());
            assertEquals(WiredUIValidator.TYPE_MISMATCH, WiredUIValidator.validate(read, 4, null));
        } finally {
            body.release();
        }
    }
}
