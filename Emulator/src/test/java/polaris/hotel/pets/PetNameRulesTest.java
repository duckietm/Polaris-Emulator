package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import polaris.messages.outgoing.catalog.PetNameErrorComposer;

/** A pet could be bought, or taken out of its box, with a name the word filter refuses when it is renamed. */
class PetNameRulesTest {
    private static final UnaryOperator<String> FILTER = value -> value.replace("Test1", "*****");

    @Test
    void everyWayToGetAPetRefusesTheSameNames() {
        assertEquals(PetNameErrorComposer.NAME_OK, PetNameRules.check("Fluffy", FILTER));
        assertEquals(PetNameErrorComposer.NAME_TO_SHORT, PetNameRules.check("ab", FILTER));
        assertEquals(PetNameErrorComposer.NAME_TO_SHORT, PetNameRules.check(null, FILTER));
        assertEquals(PetNameErrorComposer.NAME_TO_LONG, PetNameRules.check("abcdefghijklmnop", FILTER));
        assertEquals(PetNameErrorComposer.FORBIDDEN_CHAR, PetNameRules.check("Fluffy!", FILTER));
        assertEquals(PetNameErrorComposer.FORBIDDEN_WORDS, PetNameRules.check("myTest1", FILTER));
    }

    @Test
    void theAnswerNamesTheLimitOrTheCharacters() {
        assertEquals("3", PetNameRules.detail(PetNameErrorComposer.NAME_TO_SHORT, "ab"));
        assertEquals("15", PetNameRules.detail(PetNameErrorComposer.NAME_TO_LONG, "abcdefghijklmnop"));
        assertEquals("! ", PetNameRules.detail(PetNameErrorComposer.FORBIDDEN_CHAR, "a!b c!"));
        assertEquals("", PetNameRules.detail(PetNameErrorComposer.FORBIDDEN_WORDS, "myTest1"));
    }

    @Test
    void theNameCheckThePurchaseAndTheBoxAllUseIt() throws Exception {
        for (String path : new String[] {
            "catalog/CheckPetNameEvent", "catalog/CatalogPurchaseApplicationService", "rooms/pets/PetPackageNameEvent"
        }) {
            String source = Files.readString(Path.of("src/main/java/polaris/messages/incoming/" + path + ".java"));
            assertTrue(source.contains("PetNameRules.check("), path);
        }
    }
}
