package polaris.messages.outgoing.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Page 2 of a forum list announced 20 forums and wrote what was left, so the client dropped the packet. */
class GuildForumListPageTest {

    @Test
    void theCountIsWhatIsLeftAfterTheSkippedPages() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/outgoing/guilds/forums/GuildForumListComposer.java"));

        assertTrue(source.contains("int count = GuildForumThreadsComposer.pageSize(guilds.size(), this.index);"));
        assertTrue(GuildForumThreadsComposer.pageSize(25, 20) == 5);
        assertTrue(GuildForumThreadsComposer.pageSize(25, 0) == 20);
    }
}
