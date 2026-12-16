package polaris.messages.incoming.guilds;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GuildMemberRemovalPermissionContractTest {
    @Test
    void regularAdminsCannotRemovePeerAdmins() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/guilds/GuildRemoveMemberEvent.java"));

        int targetLookup = source.indexOf("GuildMember targetMember =");
        int peerAdminGuard = source.indexOf("targetMember.getRank().equals(GuildRank.ADMIN)", targetLookup);
        int ownerCheck = source.indexOf("!actorIsGuildOwner", peerAdminGuard);
        int globalCheck = source.indexOf("!actorIsGlobalGuildAdmin", ownerCheck);
        int removeMember = source.indexOf("removeMemberRow(guild, userId)", globalCheck);

        assertTrue(targetLookup > -1, "member removal should load the target membership row");
        assertTrue(peerAdminGuard > targetLookup, "member removal should detect admin targets");
        assertTrue(ownerCheck > peerAdminGuard, "peer-admin removal must require guild owner");
        assertTrue(globalCheck > ownerCheck, "peer-admin removal may also allow global guild admins");
        assertTrue(removeMember > globalCheck, "target rank authorization must run before removal");
    }

    @Test
    void pendingRequestsAreNeitherBlockedNorCountedAsMembers() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/guilds/GuildRemoveMemberEvent.java"));

        int wasRequest = source.indexOf("boolean wasRequest = targetMember.getRank().equals(GuildRank.REQUESTED);");
        int block = source.indexOf("&& !wasRequest", wasRequest);
        int decrease = source.indexOf("if (wasRequest) guild.decreaseRequestCount();", block);

        assertTrue(wasRequest > -1, "removal should know whether the target is a pending request");
        assertTrue(block > wasRequest, "only members can be blocked");
        assertTrue(decrease > block, "removing a request lowers the requests, not the members");
    }

    @Test
    void adminsMayLeaveAndABlockCountsOnce() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/guilds/GuildRemoveMemberEvent.java"));
        String manager = Files.readString(Path.of("src/main/java/polaris/hotel/guilds/GuildManager.java"));

        int selfCheck = source.indexOf("if (userId != this.client.getUser().getUserInfo().getId()");
        int peerAdminGuard = source.indexOf("targetMember.getRank().equals(GuildRank.ADMIN)", selfCheck);
        assertTrue(selfCheck > -1 && peerAdminGuard > selfCheck, "the peer-admin guard must not stop an admin leaving");

        int blocked =
                source.indexOf("if (Emulator.getGameEnvironment().getGuildManager().blockMemberRow(guild, userId)) {");
        int decrease = source.indexOf("guild.decreaseMemberCount();", blocked);
        assertTrue(blocked > -1 && decrease > blocked, "only the call that blocked the row lowers the member count");

        int row = manager.indexOf("public boolean blockMemberRow(Guild guild, int userId)");
        assertTrue(row > -1, "the block says whether it changed a row");
        assertTrue(manager.indexOf("AND level_id < ?", row) > row, "a blocked or requested row is not blocked again");
        assertTrue(manager.indexOf("return statement.executeUpdate() > 0;", row) > row, "the block reports its rows");
    }

    @Test
    void aGroupIsOnlyAnnouncedGoneOnceTheDeleteWorked() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/guilds/GuildDeleteEvent.java"));

        int delete = source.indexOf("if (!Emulator.getGameEnvironment().getGuildManager().tryDeleteGuild(guild)) {");
        int favourites = source.indexOf("new GuildFavoriteRoomUserUpdateComposer");
        int plugin = source.indexOf("new GuildDeletedEvent");
        int room = source.indexOf("new RemoveGuildFromRoomComposer");

        assertTrue(delete > -1, "the delete event must use the delete that reports failure");
        assertTrue(favourites > delete && plugin > delete && room > delete, "nothing is announced before the delete");
    }
}
