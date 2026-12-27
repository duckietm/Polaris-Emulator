package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Wired contracts refuse a player who may not trade. */
class BugHunt28ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void anInitiateTransactionRefusesAPlayerWhoMayNotTradeBeforeAnythingOpensOrPays() throws Exception {
        String text = source("hotel/items/interactions/wired/effects/WiredEffectInitTransaction.java");
        int method = text.indexOf("private void transact(");
        int refusal = text.indexOf("if (ChestTransactionFailures.skipsNonTrader(actor)) {", method);
        int donation = text.indexOf("openDonation(", method);
        int negotiation = text.indexOf(".open(", method);

        assertTrue(method >= 0 && refusal > method);
        assertTrue(refusal < donation && refusal < negotiation);
        assertTrue(text.contains("this.fail(ctx, room, contracts, ChestTransactionFailures.USER_CANT_TRADE);"));
    }
}
