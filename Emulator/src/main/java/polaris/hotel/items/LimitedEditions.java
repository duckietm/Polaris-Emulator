package polaris.hotel.items;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.catalog.CatalogPage;

/** Which furni are limited editions: sold with a stack, or already owned as a numbered copy. */
public final class LimitedEditions {
    private static final Logger LOGGER = LoggerFactory.getLogger(LimitedEditions.class);

    private LimitedEditions() {}

    /** Whether the furni is one; also true when that cannot be found out. */
    public static boolean isLimited(Item baseItem) {
        for (CatalogPage page :
                WiredPlatform.gameEnvironment().getCatalogManager().catalogPages.values()) {
            for (CatalogItem offer : page.getCatalogItems().values()) {
                if (offer.getLimitedStack() > 0 && offer.getBaseItems().contains(baseItem)) return true;
            }
        }
        try (Connection connection = WiredPlatform.database().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT 1 FROM items WHERE item_id = ? AND limited_data <> '0:0' LIMIT 1")) {
            statement.setInt(1, baseItem.getId());
            try (ResultSet row = statement.executeQuery()) {
                return row.next();
            }
        } catch (SQLException e) {
            LOGGER.error("Could not check whether {} is a limited edition", baseItem.getName(), e);
            return true;
        }
    }
}
