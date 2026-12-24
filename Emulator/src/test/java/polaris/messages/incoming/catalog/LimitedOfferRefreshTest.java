package polaris.messages.incoming.catalog;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.catalog.CatalogManager;
import polaris.hotel.catalog.CatalogPage;
import polaris.hotel.gameclients.GameClient;
import polaris.messages.ClientMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.catalog.CatalogSearchResultComposer;

/** The shop asks every twenty seconds what is left of the limited furni it shows, by the offer's own id. */
class LimitedOfferRefreshTest {
    private static final int OFFER = 4711;

    private static GameClient ask(boolean limited, boolean pageEnabled) throws Exception {
        CatalogItem item = mock(CatalogItem.class);
        when(item.isLimited()).thenReturn(limited);
        when(item.getPageId()).thenReturn(9);
        CatalogPage page = mock(CatalogPage.class);
        when(page.isEnabled()).thenReturn(pageEnabled);
        CatalogManager manager = mock(CatalogManager.class);
        setOfferDefs(manager);
        when(manager.getCatalogItem(OFFER)).thenReturn(item);
        when(manager.getCatalogPage(9)).thenReturn(page);
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getCatalogManager()).thenReturn(manager);
        GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
        ClientMessage packet = mock(ClientMessage.class);
        when(packet.readInt()).thenReturn(OFFER);

        CatalogSearchedItemEvent event = new CatalogSearchedItemEvent();
        event.client = client;
        event.packet = packet;
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
            event.handle();
        }
        return client;
    }

    private static void setOfferDefs(CatalogManager manager) throws Exception {
        var field = CatalogManager.class.getField("offerDefs");
        field.setAccessible(true);
        field.set(manager, new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap());
    }

    @Test
    void answersALimitedOfferByItsOwnId() throws Exception {
        verify(ask(true, true)).sendResponse(any(CatalogSearchResultComposer.class));
    }

    @Test
    void staysSilentForAnythingElse() throws Exception {
        verify(ask(false, true), never()).sendResponse(any(MessageComposer.class));
        verify(ask(true, false), never()).sendResponse(any(MessageComposer.class));
    }
}
