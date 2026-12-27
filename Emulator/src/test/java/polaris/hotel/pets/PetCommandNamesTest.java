package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** A pet understands the command names of the database and those of the player's own texts. */
class PetCommandNamesTest {
    private static final PetCommand SIT = command(1, "sit", 2);
    private static final PetCommand HERE = command(3, "here", 8);
    private static final PetCommand COME = command(18, "come here", 2);
    private static final List<PetCommand> COMMANDS = List.of(SIT, HERE, COME);

    private static PetCommand command(int id, String key, int level) {
        try {
            ResultSet set = Mockito.mock(ResultSet.class);
            Mockito.when(set.getInt("command_id")).thenReturn(id);
            Mockito.when(set.getString("text")).thenReturn(key);
            Mockito.when(set.getInt("required_level")).thenReturn(level);
            return new PetCommand(set, null);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theDatabaseNameWorksWithoutTranslations() {
        assertSame(SIT, PetCommandNames.NONE.find(COMMANDS, "Sit ", 1));
        assertNull(PetCommandNames.NONE.find(COMMANDS, "zit", 1));
    }

    @Test
    void theTranslationWorksBesideTheDatabaseName() {
        PetCommandNames names = PetCommandNames.parse("1=Zit\n3=Kom hier");

        assertSame(SIT, names.find(COMMANDS, "zit", 5));
        assertSame(SIT, names.find(COMMANDS, "sit", 5));
        assertSame(HERE, names.find(COMMANDS, " kom  hier", 5));
    }

    @Test
    void oneNameForTwoCommandsPicksTheOneThePetHasLearned() {
        PetCommandNames names = PetCommandNames.parse("3=Kom hier\n18=Kom hier");

        assertSame(COME, names.find(COMMANDS, "kom hier", 2));
        assertSame(HERE, names.find(COMMANDS, "kom hier", 8));
        assertSame(HERE, names.find(COMMANDS, "kom hier", 1));
    }

    @Test
    void badLinesAreLeftOut() {
        PetCommandNames names = PetCommandNames.parse("x=Zit\n=Zit\n1\n1=\n3=" + "a".repeat(200));

        assertNull(names.find(COMMANDS, "Zit", 9));
        assertNull(names.find(COMMANDS, "", 9));
        assertNull(names.find(COMMANDS, "a".repeat(200), 9));
        assertSame(PetCommandNames.NONE, PetCommandNames.parse(null));
        assertSame(PetCommandNames.NONE, PetCommandNames.parse(""));
    }
}
