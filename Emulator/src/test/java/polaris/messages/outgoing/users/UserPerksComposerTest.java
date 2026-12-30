package polaris.messages.outgoing.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.achievements.TalentTrackLevel;
import polaris.hotel.permissions.PermissionSetting;
import polaris.hotel.permissions.Rank;

class UserPerksComposerTest {
    private static final UserPerksComposer.Perk ON_BY_DEFAULT =
            new UserPerksComposer.Perk("MOUSE_ZOOM", "", "acc_perk_mouse_zoom", true);
    private static final UserPerksComposer.Perk OFF_BY_DEFAULT =
            new UserPerksComposer.Perk("CAMERA", "", "acc_camera", false);

    @Test
    void aPerkTheRankDoesNotDefineKeepsItsDefault() {
        Rank rank = new Rank(1);

        assertTrue(UserPerksComposer.isAllowed(ON_BY_DEFAULT, rank, false));
        assertFalse(UserPerksComposer.isAllowed(OFF_BY_DEFAULT, rank, false));
    }

    @Test
    void aRankCanSwitchADefaultPerkOff() {
        Rank rank = new Rank(1);
        rank.setPermission("acc_perk_mouse_zoom", PermissionSetting.DISALLOWED);

        assertFalse(UserPerksComposer.isAllowed(ON_BY_DEFAULT, rank, false));
        assertTrue(UserPerksComposer.isAllowed(ON_BY_DEFAULT, rank, true), "a plugin grant still counts");
    }

    @Test
    void everyPerkIsSentOnce() {
        Set<String> codes = new HashSet<>();

        for (UserPerksComposer.Perk perk : UserPerksComposer.PERKS) {
            assertTrue(codes.add(perk.code()), perk.code() + " is sent twice");
        }

        assertEquals(14, codes.size());
    }

    @Test
    void aPlayerIsACitizenFromTheLevelThatGivesThePerk() {
        List<TalentTrackLevel> track = List.of(level(0, false), level(2, false, "TRADE"), level(3, false, "CITIZEN"));

        assertFalse(UserPerksComposer.isCitizen(track, -1));
        assertFalse(UserPerksComposer.isCitizen(track, 2));
        assertTrue(UserPerksComposer.isCitizen(track, 3));
        assertTrue(UserPerksComposer.isCitizen(track, 4));
    }

    @Test
    void aTrackThatCannotMakeACitizenKeepsNobodyOut() {
        assertTrue(UserPerksComposer.isCitizen(List.of(), -1), "no citizenship track");
        assertTrue(UserPerksComposer.isCitizen(List.of(level(0, false), level(1, false, "TRADE")), -1), "no perk");
        assertTrue(
                UserPerksComposer.isCitizen(List.of(level(1, true), level(3, false, "CITIZEN")), 0),
                "a task that does not exist");
    }

    private static TalentTrackLevel level(int number, boolean missingAchievements, String... perks) {
        TalentTrackLevel level = mock(TalentTrackLevel.class);
        level.level = number;
        level.missingAchievements = missingAchievements;
        level.perks = perks.length == 0 ? null : perks;
        return level;
    }
}
