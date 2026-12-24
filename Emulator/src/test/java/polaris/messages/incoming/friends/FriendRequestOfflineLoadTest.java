package polaris.messages.incoming.friends;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A friend request to an offline user built the whole account before any refusal, on every repeat. */
class FriendRequestOfflineLoadTest {

    @Test
    void theCheapRefusalsComeBeforeTheAccountIsBuilt() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/friends/FriendRequestEvent.java"));
        int light = source.indexOf(
                "SELECT users.id, users_settings.block_friendrequests, EXISTS(SELECT 1 FROM users_blocked");
        int refusal = source.indexOf("this.refusedBeforeLoading(", light);
        int build = source.indexOf("targetUser = new User(set);", refusal);

        assertTrue(light > 0 && refusal > light && build > refusal);
        assertTrue(source.indexOf("Messenger.friendRequested(targetId, userId)", build) > build);
    }
}
