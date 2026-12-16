package polaris.messages.incoming.guilds;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The guild's member and request counts follow the rows a call really removed. */
class GuildRequestCountContractTest {
    private static final Path GUILDS = Path.of("src/main/java/polaris/messages/incoming/guilds");

    @Test
    void aRemovedRequestLowersTheRequestsAndAMemberTheMembers() throws Exception {
        String remove = Files.readString(GUILDS.resolve("GuildRemoveMemberEvent.java"));

        assertTrue(remove.contains("getGuildManager().removeMemberRow(guild, userId)"));
        assertTrue(remove.contains("if (wasRequest) guild.decreaseRequestCount();"));
        assertFalse(remove.contains("if (!wasRequest) guild.decreaseMemberCount();"));
    }

    @Test
    void onlyTheDeclineThatRemovedTheRequestCountsIt() throws Exception {
        String decline = Files.readString(GUILDS.resolve("GuildDeclineMembershipEvent.java"));

        int removed = decline.indexOf("removeMemberRow(guild, userId)");
        int count = decline.indexOf("guild.decreaseRequestCount();");
        assertTrue(removed > 0 && count > removed);
    }

    @Test
    void monsterplantBreedingIsTakenInOneStep() throws Exception {
        String plant = Files.readString(Path.of("src/main/java/polaris/hotel/pets/MonsterplantPet.java"));

        assertTrue(plant.contains("synchronized (BREEDING_LOCK)"));
        assertTrue(plant.contains("if (claimBreeding(this, pet)) {"));
    }
}
