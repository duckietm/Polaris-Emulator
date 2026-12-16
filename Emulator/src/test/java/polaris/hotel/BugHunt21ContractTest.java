package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Room commands that were not saved, bots that did not answer, a silenced pet that starved, team colours. */
class BugHunt21ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void hideWiredAndThePollAreSavedWithTheRoom() throws Exception {
        assertTrue(source("hotel/commands/HideWiredCommand.java")
                .contains("room.setHideWired(!room.isHideWired()); room.setNeedsUpdate(true);"));
        assertTrue(source("hotel/commands/SetPollCommand.java")
                .contains("getCurrentRoom().setPollId(pollId); // Saved with the room: it was lost on the next load. "
                        + "gameClient.getUser().getUserInfo().getCurrentRoom().setNeedsUpdate(true);"));
    }

    @Test
    void theButlerFindsItsKeywordInASentence() throws Exception {
        String butler = source("hotel/bots/ButlerBot.java");

        assertTrue(butler.contains("if (pattern.matcher(unfilteredLower).find()) {"));
        assertFalse(butler.contains("pattern.matcher(unfilteredLower).matches()"));
    }

    @Test
    void aSilencedPetStillLooksAfterItself() throws Exception {
        String pet = source("hotel/pets/Pet.java");

        assertFalse(pet.contains("if (!this.muted) { if (this.chatTimeout <= time) {"));
        assertTrue(pet.contains("private void sayUnlessMuted(PetVocal vocal) { if (!this.muted) this.say(vocal); }"));
        assertTrue(pet.contains("this.sayUnlessMuted(this.petData.randomVocal(PetVocalsType.HUNGRY)); this.eat();"));
    }

    @Test
    void onlyTheRoomOwnerAnswersTheVisitorBot() throws Exception {
        String visitor = source("hotel/bots/VisitorBot.java");

        int ownerCheck = visitor.indexOf("if (!isRoomOwner(message, this.getRoom())) return;");
        int report = visitor.indexOf("this.showedLog = true;");
        assertTrue(ownerCheck > 0 && ownerCheck < report);
    }

    @Test
    void aGamePlayerKeepsTheTeamEffect() throws Exception {
        String effect = source("messages/incoming/users/EnableEffectEvent.java");

        int guard = effect.indexOf("if (this.client.getUser().getUserInfo().getGamePlayer() != null) return;");
        assertTrue(guard > 0 && guard < effect.indexOf("if (effectId > 0)"));
    }

    @Test
    void nothingResetsTheBuildersClubCountToZero() throws Exception {
        for (String file : new String[] {
            "hotel/users/UserManager.java",
            "hotel/commands/UpdateAllCommand.java",
            "hotel/commands/UpdateCatalogCommand.java",
            "messages/rcon/UpdateCatalog.java"
        }) {
            assertFalse(source(file).contains("new CatalogModeComposer(0)"), file);
        }
        assertTrue(
                source("hotel/users/UserManager.java").contains("BuildersClubRoomSupport.sendPlacementStatus(user);"));
    }

    @Test
    void theEventCategoriesComeWithTheirOwnRequest() throws Exception {
        assertTrue(source("messages/incoming/navigator/RequestNavigatorSettingsEvent.java")
                .contains("this.client.sendResponse(new NewNavigatorEventCategoriesComposer());"));
    }
}
