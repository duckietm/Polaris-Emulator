package polaris.messages.incoming.friends;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A request between two players of whom one blocked the other is refused with the official error codes. */
class FriendRequestBlockTest {

    @Test
    void theSendersOwnBlockIsNamedFirst() {
        assertEquals(0, FriendRequestEvent.blockError(false, false));
        assertEquals(7, FriendRequestEvent.blockError(false, true));
        assertEquals(8, FriendRequestEvent.blockError(true, false));
        assertEquals(8, FriendRequestEvent.blockError(true, true));
    }
}
