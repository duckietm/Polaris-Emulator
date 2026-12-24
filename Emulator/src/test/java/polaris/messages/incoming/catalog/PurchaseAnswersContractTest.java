package polaris.messages.incoming.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.catalog.TargetOffer;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.catalog.AlertPurchaseUnavailableComposer;
import polaris.messages.outgoing.catalog.ClubGiftsComposer;

/** Refused purchases that were not answered, or answered with a second message of their own. */
class PurchaseAnswersContractTest {
    private static String source(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path + ".java"));
    }

    private static ClubGiftsComposer clubGifts(boolean member) throws Exception {
        UserStats stats = mock(UserStats.class);
        when(stats.hasActiveClub()).thenReturn(member);
        when(stats.getRemainingClubGifts()).thenReturn(3);
        when(stats.getTimeTillNextClubGift()).thenReturn(5 * 86400);
        when(stats.getPastTimeAsClub()).thenReturn(80 * 86400);
        User user = mock(User.class);
        when(user.getUserStats()).thenReturn(stats);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);

        RequestClubGiftsEvent event = new RequestClubGiftsEvent();
        event.client = client;
        event.handle();

        ArgumentCaptor<ClubGiftsComposer> answer = ArgumentCaptor.forClass(ClubGiftsComposer.class);
        verify(client).sendResponse(answer.capture());
        return answer.getValue();
    }

    @Test
    void anExpiredMemberSeesNoGiftsToTake() throws Exception {
        ClubGiftsComposer member = clubGifts(true);
        assertEquals(3, member.getAvailableGifts());
        assertEquals(5, member.getDaysTillNextGift());

        ClubGiftsComposer expired = clubGifts(false);
        assertEquals(0, expired.getAvailableGifts());
        assertEquals(0, expired.getDaysTillNextGift());
        assertEquals(80, expired.getDaysAsHc());
    }

    @Test
    void aTargetedOfferRunsOut() throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getString(any(String.class))).thenReturn("");
        when(row.getInt("end_timestamp")).thenReturn(1000);
        TargetOffer offer = new TargetOffer(row);

        assertFalse(offer.isExpired(999));
        assertTrue(offer.isExpired(1000));
        assertTrue(source("messages/incoming/handshake/UsernameEvent").contains("!offer.isExpired("));
        assertTrue(source("messages/incoming/catalog/RequestTargetOfferEvent").contains("offer.isExpired("));
        assertTrue(source("messages/incoming/catalog/PurchaseTargetOfferEvent").contains("offer.isExpired(now)"));
    }

    @Test
    void whoWasJustToldWhyIsNotToldAgain() throws Exception {
        assertEquals(2, AlertPurchaseUnavailableComposer.ALREADY_TOLD);
        assertEquals(4, source("hotel/catalog/CatalogManager").split("Composer.ALREADY_TOLD", -1).length - 1);
        assertEquals(
                3,
                source("messages/incoming/catalog/CatalogBuyItemAsGiftEvent").split("Composer.ALREADY_TOLD", -1).length
                        - 1);
    }
}
