package polaris.messages.incoming.housekeeping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.users.profile.ProfileImageService;

class HousekeepingRemoveProfileImageRankTest {

    @Test
    void thePictureOfAHigherRankIsNotRemoved() {
        ProfileImageService service = mock(ProfileImageService.class);
        when(service.ownerOf(9)).thenReturn(5);
        HousekeepingOperator operator = new HousekeepingOperator(2, "staff", "127.0.0.1", null);

        HousekeepingResult result =
                HousekeepingRemoveProfileImageEvent.remove(operator, 9, true, service, ownerId -> ownerId != 5);

        assertFalse(result.success());
        assertEquals("housekeeping.error.rank_too_high", result.message());
        verify(service, never()).removeReviewed(anyInt(), anyInt(), anyBoolean());
    }

    @Test
    void anUnknownPictureIsInvalidBeforeTheRankIsAsked() {
        ProfileImageService service = mock(ProfileImageService.class);
        when(service.ownerOf(9)).thenReturn(0);
        HousekeepingOperator operator = new HousekeepingOperator(2, "staff", "127.0.0.1", null);

        HousekeepingResult result = HousekeepingRemoveProfileImageEvent.remove(operator, 9, false, service, ownerId -> {
            throw new AssertionError("no owner to check");
        });

        assertEquals("housekeeping.error.invalid_input", result.message());
    }
}
