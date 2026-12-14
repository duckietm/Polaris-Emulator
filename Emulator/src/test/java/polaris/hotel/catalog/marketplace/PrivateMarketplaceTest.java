package polaris.hotel.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import polaris.core.ConfigurationManager;

class PrivateMarketplaceTest {
    private static final int SELLER = 7;
    private static final int FRIEND = 8;
    private static final int STRANGER = 9;

    private int posts;

    private int make(
            boolean enabled, boolean friendsOnly, int recipientId, boolean sellable, int price, int postResult) {
        return PrivateMarketplace.make(
                enabled, friendsOnly, SELLER, recipientId, sellable, price, Set.of(FRIEND)::contains, () -> {
                    this.posts++;
                    return postResult;
                });
    }

    @Test
    void postsAnOfferToAFriend() {
        assertEquals(PrivateMarketplace.OK, make(true, true, FRIEND, true, 50, PrivateMarketplace.OK));
        assertEquals(1, this.posts);
    }

    @Test
    void anyoneMayReceiveOneWhenNotFriendsOnly() {
        assertEquals(PrivateMarketplace.OK, make(true, false, STRANGER, true, 50, PrivateMarketplace.OK));
    }

    @Test
    void refusesWithoutPosting() {
        assertEquals(PrivateMarketplace.DISABLED, make(false, true, FRIEND, true, 50, PrivateMarketplace.OK));
        assertEquals(PrivateMarketplace.NO_SUCH_USER, make(true, true, 0, true, 50, PrivateMarketplace.OK));
        assertEquals(PrivateMarketplace.NOT_ALLOWED, make(true, false, SELLER, true, 50, PrivateMarketplace.OK));
        assertEquals(PrivateMarketplace.NOT_ALLOWED, make(true, true, STRANGER, true, 50, PrivateMarketplace.OK));
        assertEquals(PrivateMarketplace.NOT_SELLABLE, make(true, true, FRIEND, false, 50, PrivateMarketplace.OK));
        assertEquals(PrivateMarketplace.BAD_PRICE, make(true, true, FRIEND, true, 0, PrivateMarketplace.OK));
        assertEquals(
                PrivateMarketplace.BAD_PRICE,
                make(true, true, FRIEND, true, MarketPlace.MAXIMUM_LISTING_PRICE + 1, PrivateMarketplace.OK));
        assertEquals(0, this.posts);
    }

    @Test
    void reportsAFailedPost() {
        assertEquals(PrivateMarketplace.FAILED, make(true, true, FRIEND, true, 50, PrivateMarketplace.FAILED));
    }

    @Test
    void onlyTheRecipientMayBuy() {
        assertTrue(PrivateMarketplace.mayBuy(0, STRANGER));
        assertTrue(PrivateMarketplace.mayBuy(FRIEND, FRIEND));
        assertFalse(PrivateMarketplace.mayBuy(FRIEND, STRANGER));
    }

    @Test
    void readsItsSettingsOffAndFriendsOnlyByDefault() {
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getBoolean(PrivateMarketplace.ENABLED_KEY, false)).thenReturn(false);
        when(config.getBoolean(PrivateMarketplace.FRIENDS_ONLY_KEY, true)).thenReturn(true);
        assertFalse(PrivateMarketplace.enabled(config));
        assertTrue(PrivateMarketplace.friendsOnly(config));
        assertFalse(PrivateMarketplace.enabled(null));
        assertTrue(PrivateMarketplace.friendsOnly(null));
    }

    @Test
    void countsMinutesLeftRoundedUp() {
        int window = MarketplaceOffersQuery.LISTING_WINDOW_SECONDS;
        assertEquals(window / 60, PrivateMarketplace.minutesLeft(1000, 1000));
        assertEquals(1, PrivateMarketplace.minutesLeft(1000, 1000 + window - 30));
        assertEquals(0, PrivateMarketplace.minutesLeft(1000, 1000 + window + 5));
    }

    @Test
    void listsTheOffersMadeToTheRecipient() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet set = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(set);
        when(set.next()).thenReturn(true, true, false);
        when(set.getInt("id")).thenReturn(11, 12);
        when(set.getInt("price")).thenReturn(100, 5);
        when(set.getInt("timestamp")).thenReturn(1000, 1000);
        when(set.getString("type")).thenReturn("s", "i");
        when(set.getInt("sprite_id")).thenReturn(40, 41);
        when(set.getString("username")).thenReturn("Seller", "Other");

        List<PrivateMarketplace.Offer> offers = PrivateMarketplace.offersFor(dataSource, FRIEND, 1000);

        assertEquals(2, offers.size());
        assertEquals(
                new PrivateMarketplace.Offer(
                        11, 101, 1, 40, "Seller", MarketplaceOffersQuery.LISTING_WINDOW_SECONDS / 60),
                offers.getFirst());
        assertEquals(2, offers.get(1).furniType());
        assertEquals(6, offers.get(1).buyerPrice());
        verify(statement).setInt(1, FRIEND);
        verify(statement).setInt(2, 1000 - MarketplaceOffersQuery.LISTING_WINDOW_SECONDS);
        assertTrue(PrivateMarketplace.offersFor(dataSource, 0, 1000).size() == 0);
    }

    @Test
    void findsTheRecipientByName() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet set = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(set);
        when(set.next()).thenReturn(true);
        when(set.getInt("id")).thenReturn(FRIEND);

        assertEquals(FRIEND, PrivateMarketplace.recipientId(dataSource, " Friend "));
        verify(statement).setString(1, "Friend");
        assertEquals(0, PrivateMarketplace.recipientId(dataSource, " "));
        assertEquals(0, PrivateMarketplace.recipientId(null, "Friend"));
    }

    @Test
    void keepsPrivateOffersOutOfThePublicMarketplace() throws Exception {
        String query = Files.readString(
                Path.of("src/main/java/polaris/hotel/catalog/marketplace/MarketplaceOffersQuery.java"));
        String market = Files.readString(Path.of("src/main/java/polaris/hotel/catalog/marketplace/MarketPlace.java"));
        assertTrue(query.contains("l.recipient_id = 0"));
        assertTrue(query.contains("sl.recipient_id = 0"));
        assertTrue(market.contains("nft, recipient_id"));
        assertEquals(4, market.split("recipient_id = 0", -1).length - 1);
    }
}
