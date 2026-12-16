package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;

/**
 * A room's second event kept the start time of its first (in memory and in the database), and an extension
 * bought for a running event was never written, so the next room load ended it two hours early.
 */
class RoomPromotionRestartTest {

    @Test
    void aNewEventStartsNow() throws Exception {
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(database.getDataSource().getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(7);
        RoomPromotionManager manager = new RoomPromotionManager(room, () -> 7);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_000);
            manager.createPromotion("first", "", 1);

            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(90_000);
            manager.createPromotion("second", "", 1);
        }

        assertEquals(90_000, manager.getPromotion().getStartTimestamp());
        // The duplicate-key update writes the new start too.
        verify(statement).setInt(10, 90_000);
    }

    @Test
    void aBoughtExtensionIsSaved() throws Exception {
        String source = Files.readString(
                        Path.of("src/main/java/polaris/messages/incoming/rooms/promotions/BuyRoomPromotionEvent.java"))
                .replaceAll("\\s+", " ");
        int extend = source.indexOf("room.getPromotion().addEndTimestamp(120 * 60);");

        assertTrue(extend > 0, source);
        assertTrue(source.indexOf("room.getPromotion().needsUpdate = true;", extend) > extend);
        assertTrue(source.indexOf("room.getPromotion().save();", extend) > extend);
    }
}
