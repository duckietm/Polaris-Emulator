package polaris.hotel.users.clothingvalidation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.User;

/** The club check is off until the hotel turns it on, and then only stops players without the club. */
class ClubClothingCheckTest {
    @AfterEach
    void off() {
        ClubClothingCheck.ENABLED.set(false);
    }

    private static User user(boolean club) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserStats().hasActiveClub()).thenReturn(club);
        return user;
    }

    @Test
    void theWardrobeNeedsTheClubOnlyWhenTheHotelAsksForIt() {
        assertFalse(ClubClothingCheck.refusesWardrobe(user(false)));

        ClubClothingCheck.ENABLED.set(true);

        assertTrue(ClubClothingCheck.refusesWardrobe(user(false)));
        assertFalse(ClubClothingCheck.refusesWardrobe(user(true)));
        assertFalse(ClubClothingCheck.refusesLook(user(true), "ch-1-1"));
    }
}
