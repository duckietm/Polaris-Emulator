package polaris.messages.incoming.guilds.forums;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The thread list counts only its page and hides hidden threads; "owner only" moderation holds for hiding too. */
class GuildForumListAndModerationContractTest {
    private static String source(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path));
    }

    @Test
    void theThreadListIsFilteredBeforeItIsCountedAndPaged() throws Exception {
        String composer = source("messages/outgoing/guilds/forums/GuildForumThreadsComposer.java");

        int filter = composer.indexOf(
                "threads.removeIf(thread -> !ForumThreadState.visibleTo(thread.getState(), this.staff, this.groupAdmin));");
        int count = composer.indexOf("int count = pageSize(threads.size(), this.index);");

        assertTrue(filter > -1 && count > filter);
        // The reader-filtered list, which also carries the reader for the unread counts.
        assertTrue(source("messages/incoming/guilds/forums/GuildForumThreadsEvent.java")
                .replaceAll("\\s+", " ")
                .contains("new GuildForumThreadsComposer( guild, index, staff, groupAdmin, "));
    }

    @Test
    void hidingHonoursOwnerOnlyModeration() throws Exception {
        for (String handler : new String[] {"GuildForumModerateThreadEvent", "GuildForumModerateMessageEvent"}) {
            assertTrue(
                    source("messages/incoming/guilds/forums/" + handler + ".java")
                            .contains("if (guild.canModForum() == SettingsState.OWNER"),
                    handler);
        }
    }

    @Test
    void deletingARoomLoadsItsContentsFirst() throws Exception {
        String delete = source("messages/incoming/navigator/RequestDeleteRoomEvent.java");

        int load = delete.indexOf("room = environment.getRoomManager().loadRoom(roomId, true);");
        int deleter = delete.indexOf("RoomDeleter.delete(room, environment");
        assertTrue(load > -1 && deleter > load);
    }
}
