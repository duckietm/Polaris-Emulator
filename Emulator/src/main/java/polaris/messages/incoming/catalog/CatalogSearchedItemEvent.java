package polaris.messages.incoming.catalog;

import polaris.Emulator;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.catalog.CatalogManager;
import polaris.hotel.catalog.CatalogPage;
import polaris.hotel.catalog.CatalogPageAccessPolicy;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.CatalogSearchResultComposer;

/**
 * GetProductOffer (2594): the offer behind a catalogue search result. Only offers of a page the user may open are
 * answered, the rule a purchase is checked with, so a search never shows furni of a page closed to them (rank, club,
 * disabled). AIR's client leaves those out of its results already (HabboCatalog.createSearchResultOffer).
 */
public class CatalogSearchedItemEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int offerId = this.packet.readInt();

        CatalogManager catalogManager = Emulator.getGameEnvironment().getCatalogManager();
        int catalogItemId = catalogManager.offerDefs.get(offerId);

        if (catalogItemId != 0) {
            CatalogItem requestedItem = catalogManager.getCatalogItem(catalogItemId);
            if (requestedItem == null) {
                return;
            }

            CatalogPage page = catalogManager.getCatalogPage(requestedItem.getPageId());

            if (page != null
                    && mayShow(
                            page,
                            this.client.getUser().getUserInfo().getRank().getId(),
                            this.client.getUser().getUserStats().hasActiveClub())) {
                for (CatalogItem item : page.getCatalogItems().values()) {
                    if (item.getSearchOfferId() == offerId) {
                        this.client.sendResponse(new CatalogSearchResultComposer(item));
                        return;
                    }
                }
            }
        } else {
            this.answerLimitedOffer(catalogManager, offerId);
        }
    }

    /** The shop asks again what is left of a limited offer it shows, by the offer's own id. */
    private void answerLimitedOffer(CatalogManager catalogManager, int offerId) {
        CatalogItem item = catalogManager.getCatalogItem(offerId);
        if (item == null || !item.isLimited()) return;

        CatalogPage page = catalogManager.getCatalogPage(item.getPageId());
        if (page != null
                && mayShow(
                        page,
                        this.client.getUser().getUserInfo().getRank().getId(),
                        this.client.getUser().getUserStats().hasActiveClub())) {
            this.client.sendResponse(new CatalogSearchResultComposer(item));
        }
    }

    /** A search result is shown only when its page is open to the user, as a purchase from it would be. */
    static boolean mayShow(CatalogPage page, int userRank, boolean hasActiveClub) {
        return CatalogPageAccessPolicy.canAccess(page, userRank, hasActiveClub);
    }
}
