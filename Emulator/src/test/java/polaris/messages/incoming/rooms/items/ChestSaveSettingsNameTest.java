package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.users.User;

/** A chest's name and description go through the hotel's word filter, as a room's do. */
class ChestSaveSettingsNameTest {
    private static WordFilter filter() {
        WordFilter filter = mock(WordFilter.class);
        when(filter.filter(anyString(), any(User.class)))
                .thenAnswer(call -> call.<String>getArgument(0).replace("rude", "bobba"));
        return filter;
    }

    @Test
    void aTextTheFilterWouldChangeIsRefusedWithItsOwnReason() {
        User user = mock(User.class);

        assertNull(ChestSaveSettingsEvent.refusalOf(filter(), user, "Shop", "Come in"));
        assertEquals(
                "wiredfurni.error.unacceptable_chest_name",
                ChestSaveSettingsEvent.refusalOf(filter(), user, "rude shop", "rude"));
        assertEquals(
                "wiredfurni.error.unacceptable_chest_desc",
                ChestSaveSettingsEvent.refusalOf(filter(), user, "Shop", "rude"));
        assertNull(ChestSaveSettingsEvent.refusalOf(null, user, "rude", "rude"));
    }

    @Test
    void theRefusalComesBeforeAnythingIsSaved() throws Exception {
        String handler = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/rooms/items/ChestSaveSettingsEvent.java"));

        assertTrue(handler.indexOf("new UpdateFailedComposer(unacceptable)") < handler.indexOf("c.setName("));
    }
}
