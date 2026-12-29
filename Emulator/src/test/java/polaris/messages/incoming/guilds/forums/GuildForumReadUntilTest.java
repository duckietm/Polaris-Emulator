package polaris.messages.incoming.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.SettingsState;
import polaris.hotel.guilds.forums.ForumThread;
import polaris.hotel.guilds.forums.ForumThreadComment;

/** A forum is read up to the message its reader saw, not up to the moment the window closed. */
class GuildForumReadUntilTest {
    private static final int NOW = 5000;

    @Test
    void theMarkerStopsAtTheMessageSeen() throws Exception {
        ForumThreadComment comment = mock(ForumThreadComment.class);
        when(comment.getThreadId()).thenReturn(3);
        when(comment.getCreatedAt()).thenReturn(1200);
        ForumThread thread = mock(ForumThread.class);
        when(thread.getGuildId()).thenReturn(7);

        try (MockedStatic<ForumThreadComment> comments = mockStatic(ForumThreadComment.class);
                MockedStatic<ForumThread> threads = mockStatic(ForumThread.class)) {
            comments.when(() -> ForumThreadComment.getById(41)).thenReturn(comment);
            threads.when(() -> ForumThread.getById(3)).thenReturn(thread);

            assertEquals(1200, GuildForumMarkAsReadEvent.readUntil(7, 41, false, NOW));
            assertEquals(NOW, GuildForumMarkAsReadEvent.readUntil(7, 41, true, NOW));
            assertEquals(NOW, GuildForumMarkAsReadEvent.readUntil(8, 41, false, NOW));
            assertEquals(NOW, GuildForumMarkAsReadEvent.readUntil(7, 42, false, NOW));
            assertEquals(NOW, GuildForumMarkAsReadEvent.readUntil(7, 0, false, NOW));
        }
    }

    @Test
    void theMostActiveListKeepsItsOrderAndLeavesClosedForumsOut() {
        Guild first = forum(true, SettingsState.EVERYONE);
        Guild second = forum(true, SettingsState.EVERYONE);
        Set<Guild> listed = new LinkedHashSet<>(
                List.of(second, forum(false, SettingsState.EVERYONE), forum(true, SettingsState.MEMBERS), first));

        assertEquals(List.of(second, first), List.copyOf(GuildForumListEvent.publicForums(listed)));
    }

    @Test
    void hidingAThreadNamesWhoDidIt() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/guilds/forums/GuildForumModerateThreadEvent.java"));

        int state = source.indexOf("thread.setState(ForumThreadState.fromValue(state));");
        int admin = source.indexOf("thread.setAdminId(this.client.getUser().getUserInfo().getId());");
        assertTrue(state > 0 && admin > state && source.indexOf("thread.run()", admin) > admin, source);
    }

    private static Guild forum(boolean hasForum, SettingsState read) {
        Guild guild = mock(Guild.class);
        when(guild.hasForum()).thenReturn(hasForum);
        when(guild.canReadForum()).thenReturn(read);
        return guild;
    }
}
