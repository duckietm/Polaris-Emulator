package polaris.hotel.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import polaris.hotel.soundboard.SoundboardCatalogResult;
import polaris.hotel.soundboard.SoundboardCatalogResult.Code;
import polaris.hotel.soundboard.SoundboardFolderSync.PadOutcome;

/** Which catalog answers stop a folder sync and which only skip the one clip. */
class UpdateSoundboardCommandTest {

    @Test
    void onlyAFullCatalogOrARefusingDatabaseStopsTheSync() {
        assertEquals(PadOutcome.ADDED, UpdateSoundboardCommand.outcomeOf(SoundboardCatalogResult.success(4)));

        for (Code code : new Code[] {Code.CATALOG_FULL, Code.PERSISTENCE_FAILURE, Code.FORBIDDEN}) {
            assertEquals(PadOutcome.STOP, UpdateSoundboardCommand.outcomeOf(SoundboardCatalogResult.failure(code)));
        }

        for (Code code : new Code[] {
            Code.INVALID_NAME,
            Code.INVALID_URL,
            Code.INVALID_RANK,
            Code.INVALID_ORDER,
            Code.NOT_FOUND,
            Code.INVALID_COOLDOWN
        }) {
            assertEquals(
                    PadOutcome.SKIPPED,
                    UpdateSoundboardCommand.outcomeOf(SoundboardCatalogResult.failure(code)),
                    code.name());
        }
    }
}
