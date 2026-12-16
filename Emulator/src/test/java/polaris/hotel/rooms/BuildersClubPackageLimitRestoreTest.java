package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.UserStats;

class BuildersClubPackageLimitRestoreTest {
    @Test
    void aFailedPurchaseGivesBackTheLimitItRaised() {
        UserStats stats = mock(UserStats.class, CALLS_REAL_METHODS);
        int before = stats.getBuildersClubPackageFurniLimit();

        assertTrue(stats.raiseBuildersClubPackageFurniLimit(1000));
        assertTrue(stats.restoreBuildersClubPackageFurniLimit(1000, before));
        assertEquals(before, stats.getBuildersClubPackageFurniLimit());
    }

    @Test
    void aLimitRaisedAgainMeanwhileIsKept() {
        UserStats stats = mock(UserStats.class, CALLS_REAL_METHODS);
        stats.raiseBuildersClubPackageFurniLimit(1000);
        stats.raiseBuildersClubPackageFurniLimit(1500);

        assertFalse(stats.restoreBuildersClubPackageFurniLimit(1000, 0));
        assertFalse(stats.restoreBuildersClubPackageFurniLimit(1500, 1500));
        assertEquals(1500, stats.getBuildersClubPackageFurniLimit());
    }

    @Test
    void theClubPurchaseRestoresTheLimitWhenTheSubscriptionFails() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/catalog/CatalogPurchaseApplicationService.java"));

        int previous = source.indexOf("int previousPackageLimit =");
        int raise = source.indexOf("BuildersClubRoomSupport.raisePackageFurniLimit(", previous);
        int create = source.indexOf(".createSubscription(subscriptionType, subscriptionSeconds)", raise);
        int restore = source.indexOf("BuildersClubRoomSupport.restorePackageFurniLimit(", create);
        int refund = source.indexOf("CatalogPaymentService.refund(", create);

        assertTrue(previous > -1 && raise > previous, "the limit is read before it is raised");
        assertTrue(create > raise && restore > create && refund > create, "a failed subscription gives the limit back");
    }
}
