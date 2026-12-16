package polaris.hotel.items.interactions.wired.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.base;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredGiveRewardItem;

/**
 * Every reward row was saved with id 1, so with unique rewards the first claim marked every row as given and the
 * other rewards could never be won.
 */
class WiredGiveRewardRowIdsTest {

    @Test
    void everyRowGetsItsOwnIdAndAnOldBoxKeepsItsCount() throws Exception {
        WiredEffectGiveReward box = new WiredEffectGiveReward(1, 1, base(), "", 0, 0);
        // A box saved before the fix: the same rows, all with id 1, one reward already given.
        box.rewardItems.addAll(
                List.of(new WiredGiveRewardItem(1, true, "ADM", 50), new WiredGiveRewardItem(1, false, "123", 50)));
        box.incrementGiven();

        User user = mock(User.class);
        when(user.hasPermission(Permission.ACC_SUPERWIRED)).thenReturn(true);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);

        assertTrue(
                box.saveData(new WiredSettings(new int[] {0, 1, 0, 1}, "0,ADM,50;1,123,50", new int[0], -1), client));

        assertEquals(
                List.of(1, 2),
                box.getRewardItems().stream().map(item -> item.id).toList());
        assertEquals(1, box.getGiven(), "the same rewards under new ids are not a change");
    }
}
