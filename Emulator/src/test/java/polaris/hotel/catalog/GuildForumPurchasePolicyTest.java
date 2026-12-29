package polaris.hotel.catalog;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.guilds.Guild;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;

class GuildForumPurchasePolicyTest {
    @Test
    void theOwnerMayAlwaysBuyTheTerminal() {
        assertTrue(GuildForumPurchasePolicy.mayBuy(false, 7, 7, 1));
    }

    @Test
    void aMemberMayBuyAnotherTerminalOnlyWhenTheGroupHasAForum() {
        assertTrue(GuildForumPurchasePolicy.mayBuy(true, 7, 9, 1));
        assertFalse(GuildForumPurchasePolicy.mayBuy(false, 7, 9, 1));
    }

    @Test
    void staffMayBuyForAnyGroup() {
        assertTrue(GuildForumPurchasePolicy.mayBuy(false, 7, 9, 4));
        assertFalse(GuildForumPurchasePolicy.mayBuy(false, 7, 9, 3));
    }

    @Test
    void recognisesTheForumTerminal() {
        assertTrue(GuildForumPurchasePolicy.isForumTerminal("guild_forum"));
        assertFalse(GuildForumPurchasePolicy.isForumTerminal("guild_gate"));
    }

    @Test
    void theNoticeGoesOutOnceForEachNewForum() {
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(33);
        when(guild.getName()).thenReturn("Builders");
        GameClient client = mock(GameClient.class);

        GuildForumPurchasePolicy.announceDelivery(client, List.of());
        verify(client, never()).sendResponse(any(MessageComposer.class));

        GuildForumPurchasePolicy.announceDelivery(client, List.of(guild));
        verify(client, times(1)).sendResponse(any(BubbleAlertComposer.class));

        assertDoesNotThrow(() -> GuildForumPurchasePolicy.announceDelivery(null, List.of(guild)));
    }
}
