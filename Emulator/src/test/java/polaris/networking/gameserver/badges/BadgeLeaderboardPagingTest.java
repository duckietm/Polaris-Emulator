package polaris.networking.gameserver.badges;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import polaris.networking.gameserver.badges.BadgeLeaderboardHttpHandler.RankedUser;
import polaris.networking.gameserver.badges.BadgeLeaderboardHttpHandler.Rarity;
import polaris.networking.gameserver.badges.BadgeLeaderboardHttpHandler.UserAchievementAggregate;
import polaris.networking.gameserver.badges.BadgeLeaderboardHttpHandler.UserBadgeAggregate;

class BadgeLeaderboardPagingTest {
    private static List<RankedUser> players(int count) {
        List<RankedUser> players = new ArrayList<>();
        for (int id = 1; id <= count; id++) players.add(new RankedUser(id, "user" + id, "", count - id + 1));
        return players;
    }

    private static int rank(JsonArray entries, int index) {
        return entries.get(index).getAsJsonObject().get("rank").getAsInt();
    }

    @Test
    void aPageContinuesTheRanksOfTheWholeBoard() {
        List<RankedUser> players = players(250);

        assertEquals(100, BadgeLeaderboardHttpHandler.page(players, 0).size());
        JsonArray last = BadgeLeaderboardHttpHandler.page(players, 200);
        assertEquals(50, last.size());
        assertEquals(201, rank(last, 0));
        assertEquals(250, rank(last, 49));
    }

    @Test
    void anOffsetOutsideTheBoardIsAnEmptyPage() {
        assertTrue(BadgeLeaderboardHttpHandler.page(players(5), 5).isEmpty());
        assertTrue(
                BadgeLeaderboardHttpHandler.page(players(5), Integer.MAX_VALUE).isEmpty());
        assertEquals(0, BadgeLeaderboardHttpHandler.parseOffset("-3"));
        assertEquals(0, BadgeLeaderboardHttpHandler.parseOffset("abc"));
        assertEquals(200, BadgeLeaderboardHttpHandler.parseOffset("200"));
    }

    @Test
    void boardsRankByScoreThenUserIdAndLeaveOutWhoHasNone() {
        EnumMap<Rarity, Integer> rare = new EnumMap<>(Rarity.class);
        rare.put(Rarity.RARE, 2);
        Map<String, List<RankedUser>> boards = BadgeLeaderboardHttpHandler.rankBoards(
                List.of(
                        new UserBadgeAggregate(9, "i", "", 4, rare),
                        new UserBadgeAggregate(3, "c", "", 4, new EnumMap<>(Rarity.class)),
                        new UserBadgeAggregate(5, "e", "", 7, new EnumMap<>(Rarity.class))),
                List.of(new UserAchievementAggregate(3, "c", "", 0)));

        assertEquals(
                List.of(5, 3, 9),
                boards.get(BadgeLeaderboardHttpHandler.TOTAL_BADGES).stream()
                        .map(RankedUser::userId)
                        .toList());
        assertEquals(1, boards.get("rare").size());
        assertTrue(boards.get("unique").isEmpty());
        assertTrue(boards.get(BadgeLeaderboardHttpHandler.ACHIEVEMENT_LEVEL).isEmpty());
    }
}
