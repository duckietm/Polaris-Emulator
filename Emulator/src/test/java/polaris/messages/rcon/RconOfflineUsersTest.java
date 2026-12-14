package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The RCON commands that also reach offline users (a CMS reward or account change for somebody who is not logged in),
 * and which had no test for it: each must find an offline user and write what it gives, so they get it at the next
 * login. The commands with their own offline tests are not repeated here.
 */
class RconOfflineUsersTest {
    private static final String OFFLINE_LOOKUP = "UserManager.getOfflineUserInfo(json.user_id)";
    /** UserManager.getUserInfo(id): the loaded user, else the offline one from the database. */
    private static final String USER_INFO_LOOKUP = "getUserManager().getUserInfo(json.user_id)";

    static Map<String, String[]> commands() {
        return Map.ofEntries(
                Map.entry("GiveAchievement", new String[] {OFFLINE_LOOKUP, "online != null ? \"\" : \"offline\""}),
                Map.entry(
                        "GiveBadgeDisplay", new String[] {OFFLINE_LOOKUP, "RconFurniDelivery.deliver(", "\"offline\""}),
                Map.entry("GiveChatStyle", new String[] {OFFLINE_LOOKUP, "this.message = \"offline\""}),
                Map.entry("GiveHabbicon", new String[] {OFFLINE_LOOKUP, "this.message = \"offline\""}),
                Map.entry("GiveMarketplaceTokens", new String[] {OFFLINE_LOOKUP, "user != null ? \"\" : \"offline\""}),
                Map.entry("GivePetItem", new String[] {OFFLINE_LOOKUP, "RconFurniDelivery.deliver(", "\"offline\""}),
                Map.entry("GivePrefix", new String[] {OFFLINE_LOOKUP, "this.message = \"offline\""}),
                Map.entry("GiveRecipe", new String[] {OFFLINE_LOOKUP, "user != null ? \"\" : \"offline\""}),
                Map.entry(
                        "GiveRewardTrackPoints", new String[] {OFFLINE_LOOKUP, "online != null ? \"\" : \"offline\""}),
                Map.entry("GiveRoomAd", new String[] {OFFLINE_LOOKUP, "user != null ? \"\" : \"offline\""}),
                Map.entry("GiveTemporaryRank", new String[] {OFFLINE_LOOKUP, "\"offline\""}),
                Map.entry("GiveTrophy", new String[] {OFFLINE_LOOKUP, "RconFurniDelivery.deliver(", "\"offline\""}),
                Map.entry("GiveWheelSpins", new String[] {OFFLINE_LOOKUP, "online != null ? \"\" : \"offline\""}),
                Map.entry("BanUser", new String[] {USER_INFO_LOOKUP}),
                Map.entry("UnbanUser", new String[] {USER_INFO_LOOKUP}),
                Map.entry("ChangeRoomOwner", new String[] {USER_INFO_LOOKUP}),
                Map.entry(
                        "ModifyUserSubscription",
                        new String[] {USER_INFO_LOOKUP, "createSubscription(json.type, json.duration)"}),
                Map.entry(
                        "SetRank",
                        new String[] {"SELECT id FROM users WHERE id = ? LIMIT 1", "\"updated offline user\""}),
                Map.entry(
                        "ChangeUsername",
                        new String[] {"UPDATE users_settings SET allow_name_change = ? WHERE user_id = ? LIMIT 1"}));
    }

    static Iterable<String> commandNames() {
        return commands().keySet().stream().sorted().toList();
    }

    private static String source(String path) throws IOException {
        return Files.readString(Path.of("src/main/java/polaris/" + path));
    }

    @ParameterizedTest
    @MethodSource("commandNames")
    void reachesOfflineUsers(String command) throws IOException {
        String source = source("messages/rcon/" + command + ".java");
        for (String needed : commands().get(command)) {
            assertTrue(source.contains(needed), command + " must contain: " + needed);
        }
        assertTrue(source.contains("USER_NOT_FOUND"), command + " must answer a missing user with status 2");
    }

    @Test
    void anOfflineUserInfoReachesTheDatabase() throws IOException {
        // getUserInfo falls back to the stored user, and an offline user's stats (HC, subscriptions) are loaded from
        // the database, so modifysubscription writes the subscription row for them.
        assertTrue(source("hotel/users/UserManager.java").contains("return getOfflineUserInfo(id);"));
        assertTrue(source("hotel/users/UserInfo.java").contains("return UserStats.load(this);"));
        assertTrue(source("hotel/users/UserStats.java").contains("INSERT INTO `users_subscriptions`"));
    }

    @Test
    void aFailedOfflineNameChangeIsNotAnsweredAsSent() throws IOException {
        String source = source("messages/rcon/ChangeUsername.java");

        assertTrue(source.contains("success = false;"), "a database error must answer an error, not success");
    }
}
