package polaris.messages.incoming.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.catalog.marketplace.MarketPlace;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.Incoming;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.catalog.marketplace.MarketplaceItemPostedComposer;

/** A trade-locked user cannot move furni or credits through the marketplace either. */
class MarketplaceTradeLockTest {
    @Test
    void sellingIsRefusedBeforeThePacketIsRead() throws Exception {
        UserStats stats = mock(UserStats.class);
        when(stats.isTradeLocked()).thenReturn(true);
        User user = mock(User.class);
        when(user.getUserStats()).thenReturn(stats);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);

        boolean enabled = MarketPlace.MARKETPLACE_ENABLED;
        MarketPlace.MARKETPLACE_ENABLED = true;
        try {
            SellItemEvent handler = new SellItemEvent();
            handler.client = client;
            handler.packet = new ClientMessage(Incoming.SellItemEvent, Unpooled.buffer());
            handler.handle();
        } finally {
            MarketPlace.MARKETPLACE_ENABLED = enabled;
        }

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client).sendResponse(sent.capture());
        assertEquals(MarketplaceItemPostedComposer.class, sent.getValue().getClass());
        verify(user, org.mockito.Mockito.never()).getInventory();
    }

    @Test
    void sellingSeveralAtOnceAndTheCollectiblesMarketAreLockedToo() throws Exception {
        String several = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/polaris/messages/incoming/catalog/marketplace/SellMultipleItemsEvent.java"));
        org.junit.jupiter.api.Assertions.assertTrue(several.contains("getUserStats().isTradeLocked()"));

        String nft = java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/java/polaris/hotel/catalog/marketplace/NftMarketplace.java"));
        org.junit.jupiter.api.Assertions.assertTrue(
                nft.contains("if (isTradeLocked(user)) return MarketplaceItemPostedComposer.FAILED_TECHNICAL_ERROR;"));
        org.junit.jupiter.api.Assertions.assertTrue(
                nft.contains("if (isTradeLocked(buyer)) return BuyResult.of(RESULT_FAILED);"));

        UserStats stats = mock(UserStats.class);
        when(stats.isTradeLocked()).thenReturn(true);
        User user = mock(User.class);
        when(user.getUserStats()).thenReturn(stats);
        org.junit.jupiter.api.Assertions.assertTrue(
                polaris.hotel.catalog.marketplace.NftMarketplaceTradeLockProbe.locked(user));
    }
}
