package polaris.messages.incoming.housekeeping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A guide session row names the other person of the session and how long it took. */
class HousekeepingGuideToursTest {

    private static ResultSet session() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getInt("helper_id")).thenReturn(9);
        when(rs.getInt("noob_id")).thenReturn(7);
        when(rs.getString("helper_name")).thenReturn("Guide");
        when(rs.getString("noob_name")).thenReturn("Newbie");
        when(rs.getString("recommended")).thenReturn("yes");
        when(rs.getInt("started_at")).thenReturn(1_000);
        when(rs.getInt("ended_at")).thenReturn(1_090);
        when(rs.getInt("messages")).thenReturn(12);
        when(rs.getString("help_request")).thenReturn("How do I trade?");
        return rs;
    }

    @Test
    void theHelperSeesTheNewcomer() throws Exception {
        assertEquals(
                List.of("1090", "helper", "7", "Newbie", "yes", "90", "12", "How do I trade?"),
                HousekeepingGuideTours.userRow(session(), 9));
    }

    @Test
    void theNewcomerSeesTheHelper() throws Exception {
        assertEquals(
                List.of("1090", "newcomer", "9", "Guide", "yes", "90", "12", "How do I trade?"),
                HousekeepingGuideTours.userRow(session(), 7));
    }

    @Test
    void theListsAskTheUsersArea() {
        assertEquals(HousekeepingAreas.USERS, HousekeepingAreas.forList("user.guide_tours"));
        assertEquals(HousekeepingAreas.USERS, HousekeepingAreas.forList("hotel.guide_tours"));
        assertEquals(HousekeepingGuideTours.USER_COLUMNS.size(), 8);
    }
}
