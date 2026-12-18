package polaris.hotel.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Every transaction that writes first and pays afterwards has to roll back when the ledger refuses the payment.
 *
 * <p>{@code EconomyLedger.apply} reports a balance that cannot take the debit, or a credit that would pass
 * {@code Integer.MAX_VALUE}, by throwing {@link polaris.hotel.economy.EconomyInsufficientFundsException} and
 * {@code IllegalArgumentException}: both are unchecked. A {@code catch (SQLException e)} alone lets them escape, and
 * the {@code finally} that restores auto-commit then commits the open transaction instead of discarding it. The sale,
 * the item transfer or the claim flag landed and nobody paid.
 */
class LedgerRefusalRollsBackContractTest {
    @ParameterizedTest
    @ValueSource(
            strings = {
                "src/main/java/polaris/hotel/catalog/marketplace/MarketPlacePurchaseTransaction.java",
                "src/main/java/polaris/hotel/catalog/marketplace/MarketPlacePayoutTransaction.java",
                "src/main/java/polaris/hotel/catalog/marketplace/NftMarketplaceSaleTransaction.java",
                "src/main/java/polaris/messages/incoming/rooms/items/RedeemItemTransaction.java",
                "src/main/java/polaris/hotel/catalog/layouts/RoomBundleLayout.java",
            })
    void anUncheckedLedgerRefusalIsCaughtAndRolledBack(String path) throws Exception {
        String source = Files.readString(Path.of(path));
        String compact = source.replaceAll("\\s+", "");

        assertTrue(source.contains("setAutoCommit(false)"), path + " is expected to open a transaction of its own");
        assertTrue(
                compact.contains("catch(SQLException|RuntimeExceptione)"),
                path + " must catch the ledger's unchecked refusal, not SQLException alone");
        assertTrue(compact.contains("connection.rollback()"), path + " must roll back before auto-commit is restored");
    }
}
