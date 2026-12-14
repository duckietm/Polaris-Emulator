package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import polaris.hotel.collectibles.CollectibleData;
import polaris.hotel.collectibles.CollectibleData.Product;

class CollectibleOfflineDeliveryTest {
    private static Product product(int type, String itemTypeId) {
        return new Product("code", type, itemTypeId, 0, "common", "", List.of(), "", 0, true, 0, 0);
    }

    @Test
    void anOfflineBadgeIsWrittenOnlyWhenNotOwned() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement insert = mock(PreparedStatement.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(insert);

        assertNull(CollectibleOfflineDelivery.deliver(7, product(CollectibleData.TYPE_BADGE, "NFT01"), dataSource));

        verify(connection).prepareStatement(startsWith("INSERT INTO users_badges"));
        verify(insert).setInt(1, 7);
        verify(insert).setString(2, "NFT01");
        verify(insert).executeUpdate();
    }

    @Test
    void anEffectAlreadyOwnedForGoodIsNotGivenAgain() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement select = mock(PreparedStatement.class);
        ResultSet owned = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(startsWith("SELECT duration"))).thenReturn(select);
        when(select.executeQuery()).thenReturn(owned);
        when(owned.next()).thenReturn(true);
        when(owned.getInt("duration")).thenReturn(0);

        assertNull(CollectibleOfflineDelivery.deliver(7, product(CollectibleData.TYPE_EFFECT, "190"), dataSource));

        verify(connection, never()).prepareStatement(startsWith("INSERT INTO users_effects"));
    }

    @Test
    void aBadNumberOrAPetStaysTokenOnly() throws Exception {
        DataSource dataSource = mock(DataSource.class);

        assertNull(CollectibleOfflineDelivery.deliver(7, product(CollectibleData.TYPE_EFFECT, "x"), dataSource));
        assertNull(CollectibleOfflineDelivery.deliver(7, product(99, "1"), dataSource));

        verify(dataSource, never()).getConnection();
    }
}
