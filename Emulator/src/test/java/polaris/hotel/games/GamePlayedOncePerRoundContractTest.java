package polaris.hotel.games;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GamePlayedOncePerRoundContractTest {
    @Test
    void gamePlayedCountsOncePerRoundForItsPlayers() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/games/Game.java"));

        int removed = source.indexOf("this.roundPlayers.remove(user.getUserInfo().getId());");
        int progress = source.indexOf("&& playedRound) {", removed);
        int start = source.indexOf("public void start() {");
        int cleared = source.indexOf("this.roundPlayers.clear();", start);
        int added = source.indexOf("this.roundPlayers.add(", cleared);

        assertTrue(removed > -1 && progress > removed, "leaving counts the round once, and only for its players");
        assertTrue(cleared > start && added > cleared, "a round's players are the team members when it starts");
    }
}
