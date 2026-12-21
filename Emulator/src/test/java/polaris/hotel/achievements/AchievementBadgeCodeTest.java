package polaris.hotel.achievements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;

/**
 * The badge code is a wire value seven places used to spell by hand. One spelling keeps the progress, unlock,
 * talent-track, quiz and reward paths from drifting apart.
 */
class AchievementBadgeCodeTest {

    @Test
    void aBadgeCodeIsThePrefixTheNameAndTheLevel() throws Exception {
        assertEquals("ACH_SafetyQuizGraduate1", Achievement.badgeCode("SafetyQuizGraduate", 1));
        assertEquals("ACH_RoomEntry12", Achievement.badgeCode("RoomEntry", 12));
        assertEquals("ACH_RoomEntry3", achievement("RoomEntry").badgeCode(3));
    }

    @Test
    void theNameOfAnAchievementIsReadWithoutThePrefixWhateverCaseItCarries() {
        assertEquals("RoomEntry", Achievement.withoutBadgePrefix("ACH_RoomEntry"));
        assertEquals("RoomEntry", Achievement.withoutBadgePrefix("ach_RoomEntry"));
        assertEquals("RoomEntry", Achievement.withoutBadgePrefix("RoomEntry"));
        assertNull(Achievement.withoutBadgePrefix(null));
    }

    /** Only the leading prefix goes: a name that spells it again keeps the rest intact. */
    @Test
    void onlyTheLeadingPrefixIsRemoved() {
        assertEquals("RoomEntryACH_Friend", Achievement.withoutBadgePrefix("ACH_RoomEntryACH_Friend"));
    }

    private static Achievement achievement(String name) throws Exception {
        ResultSet set = mock(ResultSet.class);
        when(set.getInt("id")).thenReturn(1);
        when(set.getString("name")).thenReturn(name);
        when(set.getString("category")).thenReturn("explore");
        when(set.findColumn("state")).thenThrow(new SQLException("legacy projection"));
        return new Achievement(set);
    }
}
