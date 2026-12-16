package polaris.messages.outgoing.friends;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.messenger.MessengerBuddy;
import polaris.hotel.users.UserGender;

/** Every search result was sent as male, so female players were drawn with the male default look. */
class UserSearchGenderTest {

    private static MessengerBuddy buddy(UserGender gender) {
        MessengerBuddy buddy = mock(MessengerBuddy.class);
        when(buddy.getGender()).thenReturn(gender);
        return buddy;
    }

    @Test
    void femalePlayersAreSentAsFemale() {
        assertEquals(1, UserSearchResultComposer.searchGender(buddy(UserGender.M)));
        assertEquals(2, UserSearchResultComposer.searchGender(buddy(UserGender.F)));
    }
}
