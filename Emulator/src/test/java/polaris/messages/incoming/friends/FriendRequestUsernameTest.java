package polaris.messages.incoming.friends;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A friend request to a player with a name of 16 to 25 characters used to be dropped without a reply. */
class FriendRequestUsernameTest {

    @Test
    void everyNameAPlayerCanRegisterCanBeAsked() {
        assertTrue(FriendInputGuard.isValidUsername("SomeLongUsername01"));
        assertTrue(FriendInputGuard.isValidUsername("a".repeat(25)));
        assertFalse(FriendInputGuard.isValidUsername("a".repeat(26)));
        assertFalse(FriendInputGuard.isValidUsername("  "));
    }
}
