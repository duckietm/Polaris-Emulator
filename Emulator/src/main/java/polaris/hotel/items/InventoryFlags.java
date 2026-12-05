package polaris.hotel.items;

/**
 * What the inventory tells the client a furni may do, as Habbo decides it: only a tradeable furni can be sold on the
 * marketplace or recycled, and currency furni (CF_, CFC_, PF_, DF_) are never sold there. The raw items_base flags
 * alone showed untradeable and credit furni as sellable and recyclable.
 */
public final class InventoryFlags {
    private InventoryFlags() {}

    /** Whether the furni may be put on the marketplace. */
    public static boolean sellable(Item item) {
        return item != null && item.allowMarketplace() && item.allowTrade() && !isCurrencyFurni(item.getName());
    }

    /** Whether the furni may go into the recycler. */
    public static boolean recyclable(Item item) {
        return item != null && item.allowRecyle() && item.allowTrade();
    }

    static boolean isCurrencyFurni(String name) {
        return name != null
                && (name.startsWith("CF_")
                        || name.startsWith("CFC_")
                        || name.startsWith("PF_")
                        || name.startsWith("DF_"));
    }
}
