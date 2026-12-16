package polaris.hotel.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The client reads a last message id where the thread wrote 1 and the forum wrote a thread id. */
class ForumLastMessageIdTest {

    @Test
    void threadAndForumSendTheLastCommentId() throws Exception {
        String thread = Files.readString(Path.of("src/main/java/polaris/hotel/guilds/forums/ForumThread.java"));
        String forum = Files.readString(
                Path.of("src/main/java/polaris/messages/outgoing/guilds/forums/GuildForumDataComposer.java"));

        assertTrue(thread.contains("message.appendInt(lastComment != null ? lastComment.getCommentId() : 0);"));
        assertFalse(thread.contains("message.appendInt(1);"));
        assertTrue(forum.contains("response.appendInt(lastComment != null ? lastComment.getCommentId() : -1);"));
    }
}
