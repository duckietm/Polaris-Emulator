package polaris.messages.outgoing.rooms.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomMoodlightData;

class MoodLightDataComposerTest {
    @Test
    void endsWithTheOnStateAndTheDimmerItemId() {
        List<RoomMoodlightData> presets = List.of(
                new RoomMoodlightData(1, false, true, "#74F5F5", 255),
                new RoomMoodlightData(2, true, false, "#0053F7", 200, true),
                new RoomMoodlightData(3, false, true, "#000000", 255));
        ByteBuf packet = new MoodLightDataComposer(presets, true, 812).compose().get();
        packet.skipBytes(6);

        assertEquals(3, packet.readInt());
        assertEquals(2, packet.readInt());
        for (int i = 0; i < 3; i++) {
            packet.readInt();
            packet.readInt();
            packet.skipBytes(packet.readUnsignedShort());
            packet.readInt();
        }
        assertTrue(packet.readBoolean());
        assertEquals(812, packet.readInt());
        assertEquals(3, packet.readInt());
        assertFalse(packet.readBoolean());
        assertTrue(packet.readBoolean());
        assertFalse(packet.readBoolean());
        assertFalse(packet.isReadable());
    }

    @Test
    void readsTheOnStateFromTheDimmerExtradata() {
        assertTrue(MoodLightDataComposer.isEnabled("2,1,2,#FF00FF,255"));
        assertFalse(MoodLightDataComposer.isEnabled("1,1,2,#FF00FF,255"));
        assertFalse(MoodLightDataComposer.isEnabled(""));
        assertFalse(MoodLightDataComposer.isEnabled("2,x,2,#FF00FF,255"));
        assertFalse(MoodLightDataComposer.isEnabled(null));
        assertTrue(MoodLightDataComposer.isEnabled("2,1,2,#FF00FF,255,1"));
    }

    @Test
    void keepsTheFurnitureLightsFlagAsAnOptionalSixthField() {
        RoomMoodlightData plain = RoomMoodlightData.fromString("2,1,2,#FF00FF,255");
        assertFalse(plain.keepsLights());
        assertEquals("2,1,2,#FF00FF,255", plain.toString());

        plain.setKeepLights(true);
        assertEquals("2,1,2,#FF00FF,255,1", plain.toString());
        RoomMoodlightData kept = RoomMoodlightData.fromString(plain.toString());
        assertTrue(kept.keepsLights());
        assertEquals("#FF00FF", kept.getColor());
        assertEquals(255, kept.getIntensity());
    }
}
