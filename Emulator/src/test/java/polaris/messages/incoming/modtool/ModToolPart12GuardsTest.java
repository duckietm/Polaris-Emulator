package polaris.messages.incoming.modtool;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Guardian reports, moderator bans, room deletion and the visitor queue. */
class ModToolPart12GuardsTest {
    private static String source(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path));
    }

    @Test
    void aGuardianCaseNeedsReporterAndReportedInTheNamedRoom() {
        assertTrue(ModToolReportInputGuard.isGuardianReportRoom(50, 50, 50));
        assertFalse(ModToolReportInputGuard.isGuardianReportRoom(50, 51, 50), "the reporter is elsewhere");
        assertFalse(ModToolReportInputGuard.isGuardianReportRoom(50, 50, 51), "the reported user is elsewhere");
        assertFalse(ModToolReportInputGuard.isGuardianReportRoom(0, 0, 0), "nobody is in a room");
    }

    @Test
    void theBullyReportOnlyReadsTheReportersOwnRoom() throws Exception {
        String bully = source("messages/incoming/modtool/ReportBullyEvent.java");

        assertTrue(bully.contains("getUserInfo().getCurrentRoom()"));
        assertTrue(bully.contains("room.getId() == roomId"));
        assertFalse(bully.contains("getRoomManager().getRoom(roomId)"), "any room's chat could be sent");
    }

    @Test
    void aBanChecksTheRankAndRefusesAnUnknownType() throws Exception {
        String ban = source("messages/incoming/modtool/ModToolSanctionBanEvent.java");

        int rank = ban.indexOf("ModToolManager.canModerateTarget(this.client.getUser(), userId)");
        assertTrue(rank > 0, "a moderator must not ban a colleague of the same or higher rank");
        assertTrue(rank < ban.indexOf("modToolSanctions.run("), "the rank is checked before any sanction");
        assertTrue(rank < ban.indexOf(".ban(userId"), "the rank is checked before the ban");
        assertTrue(ban.contains("default:"), "an unknown ban type must not ban for zero seconds");
    }

    @Test
    void deletingARoomClearsWhatPointsAtIt() throws Exception {
        String deleter = source("hotel/rooms/RoomDeleter.java");

        assertTrue(deleter.contains("RoomVisitorQueueSupport.clear(room)"), "the waiting line goes with the room");
        assertTrue(deleter.contains("setRoomQueueId(0)"));
        assertTrue(deleter.contains("UPDATE users SET home_room = 0 WHERE home_room = ?"));
        assertTrue(deleter.contains("setHomeRoom(0)"), "an online player's home room is cleared in memory too");
        assertTrue(deleter.contains("getFavoriteRooms().rem(roomId)"));
        assertTrue(deleter.contains("\"room_bans\""));
        assertTrue(deleter.contains("\"users_favorite_rooms\""));
    }

    @Test
    void aHigherUserLimitLetsTheWaitersIn() throws Exception {
        for (String path : new String[] {
            "messages/incoming/rooms/RoomSettingsSaveEvent.java",
            "messages/incoming/housekeeping/HousekeepingSaveRoomSettingsEvent.java"
        }) {
            String save = source(path);

            assertTrue(save.contains("raisedUsersMax"), path);
            assertTrue(save.contains("roomManager.admitNextQueuedUser(room)"), path);
        }
    }
}
