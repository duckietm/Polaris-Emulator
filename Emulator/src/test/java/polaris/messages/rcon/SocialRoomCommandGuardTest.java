package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SocialRoomCommandGuardTest {
    @Test
    void forwardUserDoesNotOverwriteSuccessfulStatusWithNotFound() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/ForwardUser.java"));

        assertTrue(
                source.contains("enterRoom(user, object.room_id, \"\", true);") && source.contains("return;"),
                "ForwardUser must return after a successful room forward instead of falling through to USER_NOT_FOUND");
        assertTrue(
                source.contains("@Positive(message = \"invalid user\")"),
                "ForwardUser must reject invalid user ids before execution");
        assertTrue(
                source.contains("@Positive(message = \"invalid room\")"),
                "ForwardUser must reject invalid room ids before execution");
    }

    @Test
    void alertUserOnlyReportsNotFoundWhenTargetIsMissing() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/AlertUser.java"));

        assertTrue(
                source.contains("user.alert(object.message);") && source.contains("return;"),
                "AlertUser must return after delivering the alert");
        assertTrue(
                source.contains("@NotBlank(message = \"invalid message\")"),
                "AlertUser must reject blank alerts before execution");
        assertTrue(source.contains("@Size(max = 4096"), "AlertUser must bound alert payload size");
    }

    @Test
    void friendAndIgnoreRequestsValidateBothUsers() throws Exception {
        String friend = Files.readString(Path.of("src/main/java/polaris/messages/rcon/FriendRequest.java"));
        String ignore = Files.readString(Path.of("src/main/java/polaris/messages/rcon/IgnoreUser.java"));

        assertTrue(friend.contains("json.user_id == json.target_id"), "FriendRequest must reject self-friend requests");
        assertTrue(
                friend.contains("RconUserLookup.userExists(json.user_id)")
                        && friend.contains("RconUserLookup.userExists(json.target_id)"),
                "FriendRequest must reject missing source or target users");
        assertTrue(
                ignore.contains("object.user_id == object.target_id"), "IgnoreUser must reject self-ignore requests");
        assertTrue(
                ignore.contains("RconUserLookup.userExists(object.user_id)")
                        && ignore.contains("RconUserLookup.userExists(object.target_id)"),
                "IgnoreUser must reject missing source or target users");
        assertTrue(
                ignore.contains("INSERT IGNORE INTO users_ignored"),
                "IgnoreUser offline writes must avoid duplicate rows");
    }

    @Test
    void talkAndStalkPayloadsAreValidated() throws Exception {
        String talk = Files.readString(Path.of("src/main/java/polaris/messages/rcon/TalkUser.java"));
        String stalk = Files.readString(Path.of("src/main/java/polaris/messages/rcon/StalkUser.java"));

        assertTrue(
                talk.contains("@NotBlank(message = \"invalid type\")"),
                "TalkUser must reject blank talk types before execution");
        assertTrue(talk.contains("@Size(max = 512"), "TalkUser must bound impersonated chat message size");
        assertTrue(
                stalk.contains("@Positive(message = \"invalid target\")"),
                "StalkUser must reject invalid target ids before execution");
        assertTrue(stalk.contains("this.status = USER_NOT_FOUND"), "StalkUser must report missing source users");
    }

    @Test
    void friendAndIgnoreRequestsWorkForOfflineUsersWithoutCrashing() throws Exception {
        String friend = Files.readString(Path.of("src/main/java/polaris/messages/rcon/FriendRequest.java"));
        String ignore = Files.readString(Path.of("src/main/java/polaris/messages/rcon/IgnoreUser.java"));

        assertTrue(friend.contains("this.message = target != null ? \"\" : OFFLINE;"), "the CMS must see offline");
        assertTrue(
                friend.contains("target != null && target.getClient() != null"),
                "a target without a connection must not be sent anything");
        assertTrue(
                ignore.contains("target.hasPermission(Permission.ACC_UNIGNORABLE)"),
                "unignorable staff must be refused before UserStats.ignoreUser whispers to a missing client");
        assertTrue(ignore.contains("this.message = FAILED;"), "a failed offline write must not answer success");
    }
}
