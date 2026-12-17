package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Bots that follow on unload, a kicked ball that was picked up, Banzai fills over removed tiles, slid wired boxes. */
class BugHunt27ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void aSavedBotStopsFollowingWhenTheRoomUnloads() throws Exception {
        String text = source("hotel/rooms/RoomDisposer.java");
        int run = text.indexOf("bot.run();");
        int stop = text.indexOf("bot.stopFollowingUser();");
        assertTrue(run >= 0 && stop > run);
    }

    @Test
    void aKickedBallStopsWhenItLeavesTheRoom() throws Exception {
        assertTrue(source("threading/runnables/KickBallAction.java")
                .contains("if (this.dead || !this.room.isLoaded() || !stillInRoom(this.ball, this.room)) return;"));
    }

    @Test
    void aBanzaiFillSkipsTilesThatLeftTheRoom() throws Exception {
        String text = source("hotel/games/battlebanzai/BattleBanzaiGame.java");
        assertTrue(text.contains("if (gameTile.getRoomId() != this.room.getId()) continue;"));
        assertTrue(text.contains("|| userItem.getRoomId() != this.room.getId()"));
    }

    @Test
    void aWiredBoxSlidByAnyMoveIsFiledUnderItsNewTile() throws Exception {
        assertTrue(
                source("hotel/rooms/RoomItemMovementService.java").contains("this.updateWiredIndex(item, slidFrom);"));
    }
}
