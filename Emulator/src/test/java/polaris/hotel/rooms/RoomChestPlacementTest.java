package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.chest.ChestStorage;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.users.UserItem;

/** A chest that answers wired arrives locked in a room; a move and a room load leave the lock alone. */
class RoomChestPlacementTest {
    private static InteractionWiredChest chest(ChestStorage contents, boolean wired) {
        InteractionWiredChest chest = mock(InteractionWiredChest.class);
        when(chest.getContents()).thenReturn(contents);
        when(chest.answersWired()).thenReturn(wired);
        return chest;
    }

    @Test
    void onlyAWiredChestIsLockedAndSaved() {
        ChestStorage wired = new ChestStorage();
        InteractionWiredChest wiredChest = chest(wired, true);
        RoomChestPlacement.lockWiredChest(wiredChest);
        assertTrue(wired.isLocked());
        verify(wiredChest).persistContents();

        ChestStorage plain = new ChestStorage();
        InteractionWiredChest plainChest = chest(plain, false);
        RoomChestPlacement.lockWiredChest(plainChest);
        assertFalse(plain.isLocked());
        verify(plainChest, never()).persistContents();

        RoomChestPlacement.lockWiredChest(mock(UserItem.class));
    }

    @Test
    void onlyPlacingLocksIt() throws Exception {
        int callers = 0;
        for (String file : new String[] {
            "RoomItemPlacementService", "RoomItemMovementService", "RoomItemManager", "RoomItemOperations", "Room"
        }) {
            String source = Files.readString(Path.of("src/main/java/polaris/hotel/rooms/" + file + ".java"));
            if (source.contains("RoomChestPlacement.lockWiredChest(")) callers++;
        }
        assertEquals(1, callers);
    }
}
