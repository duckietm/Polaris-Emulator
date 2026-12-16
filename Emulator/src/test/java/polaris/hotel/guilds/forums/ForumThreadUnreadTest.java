package polaris.hotel.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A thread's unread count was every comment the first time it was sent after a start, for every reader, and 0 from
 * then on. It is now the comments posted after this reader last viewed the forum.
 */
class ForumThreadUnreadTest {

    private static ForumThreadComment postedAt(int createdAt) {
        ForumThreadComment comment = mock(ForumThreadComment.class);
        when(comment.getCreatedAt()).thenReturn(createdAt);
        return comment;
    }

    @Test
    void onlyCommentsAfterTheLastVisitAreUnread() {
        List<ForumThreadComment> comments = List.of(postedAt(100), postedAt(200), postedAt(300));

        assertEquals(3, ForumThread.unreadSince(comments, 0));
        assertEquals(1, ForumThread.unreadSince(comments, 200));
        assertEquals(0, ForumThread.unreadSince(comments, Integer.MAX_VALUE));
    }

    @Test
    void theThreadListCountsForItsReader() throws Exception {
        String composer = Files.readString(
                        Path.of("src/main/java/polaris/messages/outgoing/guilds/forums/GuildForumThreadsComposer.java"))
                .replaceAll("\\s+", " ");
        String event = Files.readString(
                        Path.of("src/main/java/polaris/messages/incoming/guilds/forums/GuildForumThreadsEvent.java"))
                .replaceAll("\\s+", " ");

        assertTrue(composer.contains("GuildForumDataComposer.getLastSeenAt(this.readerId, this.guild.getId())"));
        assertTrue(composer.contains("it.next().serialize(this.response, lastSeenAt);"));
        assertTrue(event.contains("staff, groupAdmin, this.client.getUser().getUserInfo().getId())"), event);
    }
}
