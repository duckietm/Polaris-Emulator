package polaris.hotel.games;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A tie went to whichever team the teams map gave first: only that team got "team wins" and the winner achievement,
 * while the high score boards counted every tied team as a winner.
 */
class GameWinningTeamsTest {

    private static GameTeam team(GameTeamColors color, int score) {
        GameTeam team = new GameTeam(color);
        team.addTeamScore(score);
        return team;
    }

    @Test
    void everyTeamWithTheTopScoreWins() {
        GameTeam red = team(GameTeamColors.RED, 10);
        GameTeam blue = team(GameTeamColors.BLUE, 10);
        GameTeam green = team(GameTeamColors.GREEN, 4);

        assertEquals(Set.of(red, blue), Game.winningTeams(List.of(green, red, blue)));
        assertEquals(Set.of(red), Game.winningTeams(List.of(green, red)));
    }

    @Test
    void nobodyWinsWhenNobodyScored() {
        assertTrue(Game.winningTeams(List.of(team(GameTeamColors.RED, 0), team(GameTeamColors.BLUE, 0)))
                .isEmpty());
    }
}
