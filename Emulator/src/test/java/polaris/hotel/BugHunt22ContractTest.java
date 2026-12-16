package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Hoppers, group membership, favourite badges and two packet fields that carried the wrong meaning. */
class BugHunt22ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void hoppersLookUpTheirBaseItemWhereItLives() throws Exception {
        String hopper = source("threading/runnables/hopper/HopperActionTwo.java");

        assertTrue(hopper.contains("WHERE items_hoppers.base_item = ?"));
        assertFalse(hopper.contains("items.base_item"));
        String schema = Files.readString(Path.of("src/main/resources/db/migration/V20260518000000__base_database.sql"));
        String items = schema.substring(schema.indexOf("CREATE TABLE `items` ("));
        assertFalse(items.substring(0, items.indexOf("ENGINE=")).contains("`base_item`"));
    }

    @Test
    void theRoomOwnerEarnsTheBlackHoles() throws Exception {
        assertTrue(source("hotel/items/interactions/InteractionBlackHole.java")
                .contains("AchievementManager.progressCountAchievement( room.getOwnerId(), holeCountAchievement,"));
    }

    @Test
    void aPendingRequestIsNoMembership() throws Exception {
        assertTrue(source("messages/outgoing/guilds/GuildFurniWidgetComposer.java")
                .contains("member != null && member.getMembershipStatus() == GuildMembershipStatus.MEMBER"));
        assertTrue(source("messages/outgoing/rooms/RoomDataComposer.java")
                .contains("groupMember.getMembershipStatus() == GuildMembershipStatus.MEMBER"));

        String catalog = source("hotel/catalog/CatalogManager.java");
        assertTrue(catalog.contains("member != null && member.getMembershipStatus() == GuildMembershipStatus.MEMBER"));
        assertFalse(catalog.contains(".getGuildMember(guild, user) == null"));
        assertFalse(catalog.contains(".getGuildMember(guild, user) == null)"));
    }

    @Test
    void onlyThisGroupsBadgeIsTakenOff() throws Exception {
        String remove = source("messages/incoming/guilds/GuildRemoveMemberEvent.java");
        int captured = remove.indexOf("boolean wasFavourite = user != null && user.getUserStats().guild == guildId;");
        assertTrue(captured > 0 && captured < remove.indexOf("removeMemberRow(guild, userId)"));
        assertTrue(remove.contains("if (wasFavourite && user.getUserInfo().getCurrentRoom() != null"));

        String delete = source("messages/incoming/guilds/GuildDeleteEvent.java");
        int read = delete.indexOf("user.getUserStats().guild == guild.getId()) wearingBadge.add(user);");
        assertTrue(read > 0 && read < delete.indexOf("tryDeleteGuild(guild)"));
        assertTrue(delete.contains("for (User user : wearingBadge) {"));
    }

    @Test
    void packetFieldsCarryWhatTheClientReads() throws Exception {
        assertTrue(
                source("messages/outgoing/rooms/pets/PetStatusUpdateComposer.java")
                        .contains(
                                "this.response.appendInt(this.pet.getRoomUnit().getId()); // The pet id (AIR PetStatusUpdateMessageParser); the ride flag sent here was read as the pet id. this.response.appendInt(this.pet.getId());"));
        String profile = source("messages/outgoing/users/UserProfileComposer.java");
        assertTrue(
                profile.contains(
                        "this.response.appendInt(guild.getOwnerId()); // Has forum (HabboGroupEntryData), as the group list sends it; ownership was sent here. this.response.appendBoolean(guild.hasForum());"));
    }
}
