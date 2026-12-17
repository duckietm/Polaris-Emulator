package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Banzai fills, the Freeze diagonal power-up, the tag game's shared map, bot talk filtering and sign votes. */
class BugHunt23ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void onlyWiredLocksWaitForTheBanzaiFillCooldown() throws Exception {
        String banzai = source("hotel/games/battlebanzai/BattleBanzaiGame.java");

        assertTrue(
                banzai.contains(
                        "if (user == null) { long now = System.currentTimeMillis(); if (now - this.lastFloodFillTime < FLOOD_FILL_COOLDOWN_MS) {"));
    }

    @Test
    void aLateBanzaiFillDoesNothingAfterTheRoundEnded() throws Exception {
        String banzai = source("hotel/games/battlebanzai/BattleBanzaiGame.java");
        int round = banzai.indexOf("final int round = this.rounds.get();");
        int execute = banzai.indexOf("executor.execute(() -> {", round);

        assertTrue(round > 0 && execute > round);
        assertTrue(banzai.indexOf("if (this.rounds.get() != round || this.state == GameState.IDLE) return;", execute)
                > execute);
    }

    @Test
    void theDiagonalFreezePowerUpThrowsAnXOnly() throws Exception {
        String game = source("hotel/games/freeze/FreezeGame.java");
        int diagonal = game.indexOf("case 4: {");

        assertTrue(game.indexOf("player.nextHorizontal = false; player.nextDiagonal = true;", diagonal) > diagonal);
        assertTrue(source("threading/runnables/freeze/FreezeHandleSnowballExplosion.java")
                .contains("player.nextDiagonal = false; // The next ball after a diagonal one blasts straight again."
                        + " player.nextHorizontal = true;"));
    }

    @Test
    void taggingChangesTheTaggersUnderTheGameLock() throws Exception {
        assertTrue(source("hotel/games/tag/TagGame.java")
                .contains("public synchronized void tagged(Room room, User tagger, User tagged) {"));
    }

    @Test
    void botTalkBoxesFilterWhatTheBotSays() throws Exception {
        for (String box : new String[] {"WiredEffectBotTalk.java", "WiredEffectBotTalkToUser.java"}) {
            assertTrue(source("hotel/items/interactions/wired/effects/" + box)
                    .contains("this.message = WiredEffectUserMessage.filter("));
        }
    }

    @Test
    void theVoteCounterCountsTheSignPluginsSettled() throws Exception {
        String sign = source("messages/incoming/rooms/users/RoomUserSignEvent.java");

        assertTrue(sign.contains("counter.vote(room, userId, event.sign);"));
        assertFalse(sign.contains("counter.vote(room, userId, signId);"));
    }
}
