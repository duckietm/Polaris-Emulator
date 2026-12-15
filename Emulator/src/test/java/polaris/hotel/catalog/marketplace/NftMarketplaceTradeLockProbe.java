package polaris.hotel.catalog.marketplace;

import polaris.hotel.users.User;

/** Lets tests outside the package ask the collectibles market whether a player is trade locked. */
public final class NftMarketplaceTradeLockProbe {
    private NftMarketplaceTradeLockProbe() {}

    public static boolean locked(User user) {
        return NftMarketplace.isTradeLocked(user);
    }
}
