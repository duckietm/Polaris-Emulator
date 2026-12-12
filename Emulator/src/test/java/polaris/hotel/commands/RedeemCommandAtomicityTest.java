package polaris.hotel.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * :redeem has to be all or nothing per furni, like the redeem packet. It used to hand
 * over every currency first and queue the deletes on the persistence pool, so anything
 * between the two - an error, a shutdown - left the user with both the credits and the
 * furni.
 */
class RedeemCommandAtomicityTest {

    private static final Path SOURCE = Path.of("src/main/java/polaris/hotel/commands/RedeemCommand.java");

    private static String source() throws Exception {
        return Files.readString(SOURCE);
    }

    @Test
    void itUsesTheSameTransactionTheRedeemPacketUses() throws Exception {
        String source = source();

        assertTrue(source.contains("RedeemItemTransaction.commit("), "the delete and the payment share a transaction");
        assertTrue(
                source.contains("LedgerWalletMutation.applyCommitted("),
                "the in-memory balance follows the committed result");
    }

    @Test
    void nothingIsGivenOutsideThatTransaction() throws Exception {
        String source = source();

        assertFalse(source.contains("giveCredits("), "credits come from the transaction now:\n" + source);
        assertFalse(source.contains("givePixels("), "pixels come from the transaction now:\n" + source);
        assertFalse(source.contains("givePoints("), "points come from the transaction now:\n" + source);
        assertFalse(
                source.contains("QueryDeleteUserItems"),
                "the furni is deleted inside the transaction, not queued for later:\n" + source);
    }

    @Test
    void aFurniThatDidNotCommitGoesBackAndIsNotCounted() throws Exception {
        String source = source();

        int commit = source.indexOf("RedeemItemTransaction.commit(");
        int bail = source.indexOf("if (mutation == null) {", commit);
        int putBack = source.indexOf("inventory.addItem(redeemable.item());", bail);
        int count = source.indexOf("addRedeemPoints(redeemed", commit);

        assertTrue(bail > commit, "a commit that did not happen stops this furni:\n" + source);
        assertTrue(putBack > bail, "the furni of a commit that did not happen goes back to the inventory");
        assertTrue(bail < count, "only what committed is reported to the user");
    }

    @Test
    void aFurniAPluginKeepsInTheInventoryIsNotPaidFor() throws Exception {
        String source = source();

        int removal = source.indexOf("if (!inventory.tryRemoveUserItem(redeemable.item())) continue;");
        int commit = source.indexOf("RedeemItemTransaction.commit(");

        assertTrue(
                removal >= 0 && removal < commit, "the furni leaves the inventory before it is paid for:\n" + source);
    }
}
