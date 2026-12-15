package polaris.messages.outgoing.catalog.marketplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.netty.buffer.ByteBuf;
import org.junit.jupiter.api.Test;

class MarketplaceBuyErrorComposerTest {
    private static ByteBuf body(MarketplaceBuyErrorComposer composer) {
        ByteBuf packet = composer.compose().get();
        packet.skipBytes(6);
        return packet;
    }

    @Test
    void writesResultNewOfferNewPriceAndRequestedOfferInTheOrderClientsRead() {
        ByteBuf packet =
                body(new MarketplaceBuyErrorComposer(MarketplaceBuyErrorComposer.NOT_ENOUGH_CREDITS, 0, 41, 250));

        assertEquals(MarketplaceBuyErrorComposer.NOT_ENOUGH_CREDITS, packet.readInt());
        assertEquals(0, packet.readInt());
        assertEquals(250, packet.readInt());
        assertEquals(41, packet.readInt());
        assertFalse(packet.isReadable());
    }

    @Test
    void aSoldOutOfferNamesTheRequestedOfferLast() {
        ByteBuf packet = body(new MarketplaceBuyErrorComposer(MarketplaceBuyErrorComposer.SOLD_OUT, 0, 41, 0));

        assertEquals(MarketplaceBuyErrorComposer.SOLD_OUT, packet.readInt());
        assertEquals(0, packet.readInt());
        assertEquals(0, packet.readInt());
        assertEquals(41, packet.readInt());
    }

    @Test
    void anUpdatedOfferCarriesItsNewIdAndPriceAndTheRequestedOffer() {
        MarketplaceBuyErrorComposer composer = MarketplaceBuyErrorComposer.updated(77, 120, 41);
        ByteBuf packet = body(composer);

        assertEquals(MarketplaceBuyErrorComposer.UPDATES, packet.readInt());
        assertEquals(77, packet.readInt());
        assertEquals(120, packet.readInt());
        assertEquals(41, packet.readInt());
        assertEquals(41, composer.getOfferId());
        assertEquals(120, composer.getPrice());
    }
}
