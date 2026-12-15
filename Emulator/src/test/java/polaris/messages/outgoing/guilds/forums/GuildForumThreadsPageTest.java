package polaris.messages.outgoing.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A page announces only the threads it carries. */
class GuildForumThreadsPageTest {

    @Test
    void thePageCountsWhatIsLeftFromItsIndex() {
        assertEquals(20, GuildForumThreadsComposer.pageSize(25, 0));
        assertEquals(5, GuildForumThreadsComposer.pageSize(25, 20));
        assertEquals(0, GuildForumThreadsComposer.pageSize(25, 40));
        assertEquals(3, GuildForumThreadsComposer.pageSize(3, 0));
    }
}
