package polaris.hotel.items.interactions;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** A love lock stayed taken for good once a participant left the room without closing the dialog. */
class LoveLockParticipantsTest {

    @Test
    void theFirstParticipantLeavingEndsTheSession() {
        assertArrayEquals(new int[] {0, 0}, InteractionLoveLock.presentParticipants(1, 2, Set.of(2)::contains));
        assertArrayEquals(new int[] {0, 0}, InteractionLoveLock.presentParticipants(1, 0, Set.<Integer>of()::contains));
    }

    @Test
    void theSecondParticipantLeavingFreesTheirPlace() {
        assertArrayEquals(new int[] {1, 0}, InteractionLoveLock.presentParticipants(1, 2, Set.of(1)::contains));
    }

    @Test
    void participantsInTheRoomKeepTheirPlaces() {
        assertArrayEquals(new int[] {1, 2}, InteractionLoveLock.presentParticipants(1, 2, Set.of(1, 2)::contains));
        assertArrayEquals(new int[] {0, 0}, InteractionLoveLock.presentParticipants(0, 0, Set.<Integer>of()::contains));
    }
}
