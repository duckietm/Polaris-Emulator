package polaris.messages.incoming.guilds;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The member who lost their admin rights got a group panel built from the remover's session. */
class GuildRemoveAdminInfoTest {

    @Test
    void thePanelIsBuiltForTheMemberItIsSentTo() throws Exception {
        String source = Files.readString(
                        Path.of("src/main/java/polaris/messages/incoming/guilds/GuildRemoveAdminEvent.java"))
                .replaceAll("//[^\\n]*", "")
                .replaceAll("\\s+", " ");

        assertTrue(source.contains("new GuildInfoComposer( guild, user.getClient(),"), source);
        assertFalse(source.contains("new GuildInfoComposer( guild, this.client,"));
    }
}
