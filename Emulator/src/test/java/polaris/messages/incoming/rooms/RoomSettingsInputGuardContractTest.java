package polaris.messages.incoming.rooms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RoomSettingsInputGuardContractTest {
    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/messages/incoming/rooms/RoomSettingsSaveEvent.java"));
    }

    @Test
    void roomStateAndTagCountAreValidatedWithoutModuloOrTruncation() throws Exception {
        String source = source();

        int stateRead = source.indexOf("int stateId = this.packet.readInt()");
        // Door modes are not contiguous (friends only is 7), so the state is looked up by its number, never indexed.
        int stateAssign = source.indexOf("RoomState state = RoomState.fromState(stateId)", stateRead);
        int stateGuard = source.indexOf("if (state == null)", stateAssign);
        int tagCount = source.indexOf("int count = this.packet.readInt()", stateGuard);
        int tagGuard = source.indexOf("count < 0 || count > MAX_TAGS", tagCount);
        int tagLoop = source.indexOf("for (int i = 0; i < count; i++)", tagGuard);

        assertTrue(source.contains("MAX_TAGS = 2"), "Room settings tag count should have an explicit cap");
        assertTrue(
                !source.contains("% RoomState.values().length"),
                "Room state must not use modulo because negative values can crash or remap input");
        assertTrue(
                !source.contains("Math.min(this.packet.readInt(), 2)"),
                "Room settings must reject oversized tag counts instead of truncating and desynchronizing the packet");
        assertTrue(
                stateRead > -1 && stateAssign > stateRead && stateGuard > stateAssign,
                "Room state must be looked up by its number and an unknown one refused");
        assertTrue(!source.contains("RoomState.values()[stateId]"), "Room state must never index RoomState.values()");
        assertTrue(
                tagCount > -1 && tagGuard > tagCount && tagLoop > tagGuard,
                "Tag count must be range-checked before reading tag strings");
    }

    @Test
    void roomSettingsOptionsAreValidatedBeforeMutatingRoom() throws Exception {
        String source = source();

        int tradeMode = source.indexOf("int tradeMode = this.packet.readInt()");
        int validation = source.indexOf("!isInRange(tradeMode, 0, MAX_OPTION_LEVEL)", tradeMode);
        int setTags = source.indexOf("room.setTags(tags.toString())", validation);
        int setChatDistance = source.indexOf("room.setChatDistance(options.chatDistance())", setTags);
        int readBasics = source.indexOf("RoomBasics basics = this.readBasics(room)");
        int readOptions = source.indexOf("RoomOptions options = this.readOptions()", readBasics);
        int readExtras = source.indexOf("RoomExtras extras = this.readExtras(room)", readOptions);
        int firstWrite = source.indexOf("this.applyBasics(room, basics)", readExtras);

        assertTrue(
                source.contains("MAX_ROOM_PASSWORD_LENGTH = 64"),
                "Room password should have a bounded server-side length");
        assertTrue(source.contains("MAX_USERS_MAX = 200"), "Room capacity should have a bounded server-side maximum");
        assertTrue(
                source.contains("MIN_CHAT_DISTANCE = 1") && source.contains("MAX_CHAT_DISTANCE = 99"),
                "Room chat distance should be explicitly bounded");
        assertTrue(
                !source.contains("Math.abs(this.packet.readInt())"),
                "Room settings must reject invalid chat distance instead of converting negative values");
        assertTrue(validation > tradeMode, "Room options must be validated after reading them");
        assertTrue(validation < setTags, "Room options must be validated before mutating room fields");
        assertTrue(setChatDistance > setTags, "Validated chat distance should be applied after the guard block");
        assertTrue(
                readBasics > -1 && readOptions > readBasics && readExtras > readOptions && firstWrite > readExtras,
                "The whole packet must be read and checked before the first room field is written");
        assertTrue(
                source.contains("private static boolean isInRange"),
                "Room settings should use one clear range helper for numeric option guards");
    }
}
