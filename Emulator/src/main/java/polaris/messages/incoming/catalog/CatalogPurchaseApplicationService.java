package polaris.messages.incoming.catalog;

import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.core.TextsManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.bots.BotManager;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.catalog.CatalogManager;
import polaris.hotel.catalog.CatalogPage;
import polaris.hotel.catalog.CatalogPageAccessPolicy;
import polaris.hotel.catalog.CatalogPaymentService;
import polaris.hotel.catalog.CatalogPurchaseMath;
import polaris.hotel.catalog.ClubOffer;
import polaris.hotel.catalog.LtdRaffleManager;
import polaris.hotel.catalog.layouts.BuildersClubAddonsLayout;
import polaris.hotel.catalog.layouts.BuildersClubFrontPageLayout;
import polaris.hotel.catalog.layouts.BuildersClubLoyaltyLayout;
import polaris.hotel.catalog.layouts.ClubBuyLayout;
import polaris.hotel.catalog.layouts.LoyaltyVipBuyLayout;
import polaris.hotel.catalog.layouts.RecentPurchasesLayout;
import polaris.hotel.catalog.layouts.RoomBundleLayout;
import polaris.hotel.catalog.layouts.VipBuyLayout;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.permissions.Permission;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.pets.PetManager;
import polaris.hotel.pets.PetNameRules;
import polaris.hotel.rooms.BuildersClubRoomSupport;
import polaris.hotel.users.UserBadge;
import polaris.hotel.users.UserInventory;
import polaris.hotel.users.inventory.BadgesComponent;
import polaris.hotel.users.subscriptions.Subscription;
import polaris.messages.outgoing.catalog.AlertPurchaseFailedComposer;
import polaris.messages.outgoing.catalog.AlertPurchaseUnavailableComposer;
import polaris.messages.outgoing.catalog.BuildersClubFurniCountComposer;
import polaris.messages.outgoing.catalog.BuildersClubSubscriptionStatusComposer;
import polaris.messages.outgoing.catalog.NotEnoughPointsTypeComposer;
import polaris.messages.outgoing.catalog.PetNameErrorComposer;
import polaris.messages.outgoing.catalog.PurchaseOKComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertKeys;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.messages.outgoing.navigator.CanCreateRoomComposer;
import polaris.messages.outgoing.users.AddUserBadgeComposer;
import polaris.messages.outgoing.users.UserClubComposer;
import polaris.threading.ThreadPooling;

final class CatalogPurchaseApplicationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(CatalogPurchaseApplicationService.class);

    private final GameClient client;
    private final GameEnvironment environment;
    private final TextsManager texts;

    CatalogPurchaseApplicationService(
            GameClient client, GameEnvironment environment, TextsManager texts, ThreadPooling threading) {
        this.client = client;
        this.environment = environment;
        this.texts = texts;
    }

    void purchase(CatalogPurchaseCommand command) {
        int pageId = command.pageId();
        int itemId = command.itemId();
        String extraData = command.extraData();
        int count = command.count();

        if (this.inventoryFull()) {
            return;
        }

        CatalogManager catalogManager = this.environment.getCatalogManager();
        CatalogPage page = new CatalogPurchasePageResolver(catalogManager)
                .resolve(
                        command,
                        candidate -> CatalogPageAccessPolicy.canAccess(
                                candidate,
                                this.client.getUser().getUserInfo().getRank().getId(),
                                this.client.getUser().getUserStats().hasActiveClub()));

        if (pageId != -12345678 && pageId != -1 && page instanceof RoomBundleLayout roomBundle) {
            this.purchaseRoomBundle(roomBundle);
            return;
        }

        if (page == null) {
            this.refuseMissingPage(catalogManager, pageId, itemId);
            return;
        }

        if (page.getRank() > this.client.getUser().getUserInfo().getRank().getId()) {
            this.client.sendResponse(new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
            return;
        }

        if (this.isClubOfferPage(page)) {
            this.purchaseClubOffer(page, itemId, count);
            return;
        }

        CatalogItem item = this.resolveOffer(page, itemId);

        if (this.companionLimitsRefuse(item, extraData)) {
            return;
        }

        // AIR 13 does not sell a limited-edition item to whoever clicked first: the buyers
        // of the same offer are collected for a few seconds and then drawn for the copies
        // that are left. When the raffle takes this purchase it also completes it, so
        // there is nothing more to do here.
        if (LtdRaffleManager.enter(this.environment.getCatalogManager(), page, item, this.client.getUser())) {
            return;
        }

        this.environment.getCatalogManager().purchaseItem(page, item, this.client.getUser(), count, extraData, false);
    }

    /** Refuses a purchase when the buyer's inventory is over its size, or cannot be read to tell. */
    private boolean inventoryFull() {
        try {
            if (this.client.getUser().getInventory().getItemsComponent().itemCount() > UserInventory.MAXIMUM_ITEMS) {
                this.client.getUser().alert(this.texts.getValue("inventory.full"));
                this.refuseAfterAlert();
                return true;
            }
        } catch (Exception e) {
            LOGGER.error("Purchase refused for user {}: their inventory could not be read", this.buyerId(), e);
            this.client.sendResponse(
                    new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR).compose());
            return true;
        }

        return false;
    }

    /**
     * Sells the room of a room bundle page: checks the price and the buyer's room limit, takes the price, creates the
     * room (refunding when it cannot be created) and hands over the badges of the bundle.
     */
    private void purchaseRoomBundle(RoomBundleLayout page) {
        CatalogItem roomBundleItem = null;
        for (CatalogItem object : page.getCatalogItems().values()) {
            roomBundleItem = object;
            break;
        }

        if (roomBundleItem == null) {
            this.client.sendResponse(new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR));
            return;
        }

        int roomCredits;
        int roomPoints;
        try {
            roomCredits =
                    CatalogPurchaseMath.requireNonNegative(roomBundleItem.getCredits(), "room bundle credit price");
            roomPoints = CatalogPurchaseMath.requireNonNegative(roomBundleItem.getPoints(), "room bundle points price");
        } catch (IllegalArgumentException _) {
            this.client.sendResponse(new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
            return;
        }

        if (this.refusedForBalance(roomCredits, roomPoints, roomBundleItem.getPointsType())) {
            return;
        }
        int roomCount = this.environment.getRoomManager().countRoomsForUser(this.client.getUser());
        int maxRooms = RankLimits.rooms(this.client.getUser());

        if (roomCount >= maxRooms) { // checks if a user has the maximum rooms
            this.client.sendResponse(
                    new CanCreateRoomComposer(roomCount, maxRooms)); // if so throws the max room error.
            this.client.sendResponse(new PurchaseOKComposer(
                    null)); // Send this so the alert disappears, not sure if this is how it should be
            // handled :S
            return;
        }
        // One purchase at a time per buyer, paid before the room exists: the payment service takes the price
        // against the ledger at once, so a balance spent meanwhile refuses the purchase instead of leaving a free room.
        synchronized (this.client.getUser().getUserStats()) {
            if (this.client.getUser().getUserStats().isPurchasingFurniture) {
                this.client.sendResponse(new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR));
                return;
            }
            this.client.getUser().getUserStats().isPurchasingFurniture = true;
        }

        try {
            int paidCredits = this.client.getUser().hasPermission(Permission.ACC_INFINITE_CREDITS) ? 0 : roomCredits;
            int paidPoints = this.client.getUser().hasPermission(Permission.ACC_INFINITE_POINTS) ? 0 : roomPoints;
            int pointsType = roomBundleItem.getPointsType();
            if (!CatalogPaymentService.tryTake(this.client.getUser(), paidCredits, pointsType, paidPoints)) {
                this.client.sendResponse(
                        new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
                return;
            }

            // Every outcome but a room that exists gives the price back: buyRoom said nothing, so a room it could not
            // create, or one past the room limit, kept the payment.
            boolean bought;
            try {
                bought = page.tryBuyRoom(this.client.getUser());
            } catch (RuntimeException e) {
                LOGGER.error("Room bundle purchase failed for user {}", this.buyerId(), e);
                bought = false;
            }
            if (!bought) {
                CatalogPaymentService.refund(this.client.getUser(), paidCredits, pointsType, paidPoints);
                this.client.sendResponse(new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR));
                return;
            }

            this.client.sendResponse(new PurchaseOKComposer()); // Sends the composer to close the window.

            this.giveBundleBadges(roomBundleItem);
        } finally {
            synchronized (this.client.getUser().getUserStats()) {
                this.client.getUser().getUserStats().isPurchasingFurniture = false;
            }
        }
    }

    /**
     * Refuses a price the buyer's balance does not cover with NOT_ENOUGH_BALANCE, the reply Habbo gives and the
     * client turns into its "not enough credits" or "not enough points" dialog.
     */
    private boolean refusedForBalance(int credits, int points, int pointsType) {
        boolean notEnoughCredits = credits > this.client.getUser().getUserInfo().getCredits();
        boolean notEnoughPoints = points > this.client.getUser().getUserInfo().getCurrencyAmount(pointsType);
        if (!notEnoughCredits && !notEnoughPoints) {
            return false;
        }

        this.client.sendResponse(new NotEnoughPointsTypeComposer(notEnoughCredits, notEnoughPoints, pointsType));
        return true;
    }

    /** Gives the buyer each badge of a bought room bundle they do not have yet. */
    private void giveBundleBadges(CatalogItem roomBundleItem) {
        roomBundleItem.getBaseItems().stream()
                .filter(i -> i.getType() == FurnitureType.BADGE)
                .forEach(i -> {
                    if (!this.client
                            .getUser()
                            .getInventory()
                            .getBadgesComponent()
                            .hasBadge(i.getName())) {
                        UserBadge badge = BadgesComponent.createBadge(i.getName(), this.client.getUser());
                        if (badge == null) return;
                        this.client.sendResponse(new AddUserBadgeComposer(badge));
                        Map<String, String> keys = new HashMap<>();
                        keys.put("display", "BUBBLE");
                        keys.put("image", "${image.library.url}album1584/" + badge.getCode() + ".gif");
                        keys.put("message", this.texts.getValue("commands.generic.cmd_badge.received"));
                        this.client.sendResponse(new BubbleAlertComposer(BubbleAlertKeys.RECEIVED_BADGE.key, keys));
                    }
                });
    }

    /** Logs why a purchase has no page the buyer may use and tells them it failed. */
    private void refuseMissingPage(CatalogManager catalogManager, int pageId, int itemId) {
        // A purchase from a search result (page -1 or -12345678) is checked against the offer's own page: report that
        // one, not the placeholder.
        if (pageId == -1 || pageId == -12345678) {
            CatalogItem searched = catalogManager.getCatalogItem(itemId);
            if (searched != null) pageId = searched.getPageId();
        }
        CatalogPage requested = catalogManager.getCatalogPage(pageId);
        LOGGER.warn(
                "Purchase refused for user {}: catalog page {} (offer {}) {}",
                this.buyerId(),
                pageId,
                itemId,
                requested == null
                        ? "does not exist"
                        : "is not open to them (enabled=" + requested.isEnabled() + ", min_rank=" + requested.getRank()
                                + ", club_only=" + requested.isClubOnly() + ")");
        this.client.sendResponse(new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR).compose());
    }

    /**
     * Sells a Habbo Club, Builders Club or Builders Club addon offer of the page's window, count times, one purchase
     * at a time per buyer: takes the price, then grants the subscription or the addon furni, refunding when the
     * subscription cannot be created.
     */
    private void purchaseClubOffer(CatalogPage page, int itemId, int count) {
        synchronized (this.client.getUser().getUserStats()) {
            if (this.client.getUser().getUserStats().isPurchasingFurniture) {
                this.client.sendResponse(new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR));
                return;
            }
            this.client.getUser().getUserStats().isPurchasingFurniture = true;
        }

        try {
            ClubOffer item = this.environment.getCatalogManager().clubOffers.get(itemId);

            if (item == null || !item.belongsToWindow(this.getClubOfferWindowId(page))) {
                this.client.sendResponse(
                        new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR).compose());
                return;
            }

            int totalDays;
            int totalCredits;
            int totalDuckets;
            int subscriptionSeconds;
            try {
                totalDays = CatalogPurchaseMath.checkedPrice(item.getDays(), count);
                totalCredits = CatalogPurchaseMath.checkedPrice(item.getCredits(), count);
                totalDuckets = CatalogPurchaseMath.checkedPrice(item.getPoints(), count);
                subscriptionSeconds =
                        item.isBuildersClubAddon() ? 0 : CatalogPurchaseMath.checkedSubscriptionSeconds(totalDays);
            } catch (IllegalArgumentException _) {
                this.client.sendResponse(
                        new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
                return;
            }

            if (totalDays > 0) {
                if (this.refusedForBalance(totalCredits, totalDuckets, item.getPointsType())) {
                    return;
                }

                int paidCredits =
                        this.client.getUser().hasPermission(Permission.ACC_INFINITE_CREDITS) ? 0 : totalCredits;
                int paidPoints = this.client.getUser().hasPermission(Permission.ACC_INFINITE_POINTS) ? 0 : totalDuckets;
                if (!CatalogPaymentService.tryTake(
                        this.client.getUser(), paidCredits, item.getPointsType(), paidPoints)) {
                    this.client.sendResponse(
                            new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
                    return;
                }

                if (item.isBuildersClubAddon()) {
                    this.client.getUser().getUserStats().addBuildersClubBonusFurni(totalDays);
                    this.client.sendResponse(
                            new BuildersClubFurniCountComposer(BuildersClubRoomSupport.getTrackedFurniCount(
                                    this.client.getUser().getUserInfo().getId())));
                    this.client.sendResponse(new BuildersClubSubscriptionStatusComposer(this.client.getUser()));
                } else {
                    String subscriptionType =
                            item.isBuildersClubSubscription() ? Subscription.BUILDERS_CLUB : Subscription.CLUB;

                    int previousPackageLimit =
                            this.client.getUser().getUserStats().getBuildersClubPackageFurniLimit();
                    if (item.isBuildersClubSubscription()) {
                        // Raised before the subscription so its made/extended notice shows the new limit.
                        BuildersClubRoomSupport.raisePackageFurniLimit(this.client.getUser(), item.getDays());
                    }

                    if (this.client.getUser().getUserStats().createSubscription(subscriptionType, subscriptionSeconds)
                            == null) {
                        if (item.isBuildersClubSubscription()) {
                            BuildersClubRoomSupport.restorePackageFurniLimit(
                                    this.client.getUser(), previousPackageLimit);
                        }
                        CatalogPaymentService.refund(
                                this.client.getUser(), paidCredits, item.getPointsType(), paidPoints);
                        this.client.sendResponse(
                                new AlertPurchaseFailedComposer(AlertPurchaseFailedComposer.SERVER_ERROR).compose());
                        return;
                    }

                    if (!item.isBuildersClubSubscription()) {
                        this.client.sendResponse(UserClubComposer.afterPurchase(this.client.getUser()));
                    }
                }

                this.client.sendResponse(new PurchaseOKComposer(null));
                this.client.sendResponse(new InventoryRefreshComposer());

                this.client.getUser().getUserStats().run();
            } else {
                // An offer of no days gives nothing: end the purchase the client waits for.
                this.refusePurchase();
            }
        } finally {
            synchronized (this.client.getUser().getUserStats()) {
                this.client.getUser().getUserStats().isPurchasingFurniture = false;
            }
        }
    }

    /**
     * The offer the buyer asked for: from their recent purchases on that page, else by catalog item id, else by the
     * offer id the search results send. Null, logged, when the page does not hold it.
     */
    private CatalogItem resolveOffer(CatalogPage page, int itemId) {
        CatalogItem item;

        if (page instanceof RecentPurchasesLayout) {
            item = this.resolveRecentPurchase(itemId);
        } else item = page.getCatalogItem(itemId);

        if (item == null && !(page instanceof RecentPurchasesLayout)) {
            for (CatalogItem candidate : page.getCatalogItems().values()) {
                if (candidate != null && candidate.getOfferId() == itemId) {
                    item = candidate;
                    break;
                }
            }
        }

        if (item == null) {
            LOGGER.warn(
                    "Purchase refused for user {}: offer {} is not on catalog page {} ({})",
                    this.buyerId(),
                    itemId,
                    page.getId(),
                    page.getCaption());
        }

        return item;
    }

    /**
     * An offer bought again from "recent purchases".
     *
     * <p>The buyer's recent list holds the {@link CatalogItem} instance as it was when they
     * bought it, and the page that sells it is never looked at again. Buying through this page
     * therefore used to ignore everything the offer's real page says now: a page since disabled
     * or hidden, its minimum rank, its club requirement - and the price, which was charged from
     * the stale cached instance. The live offer is re-read by id and its own page re-checked
     * with the same policy a direct purchase goes through.
     *
     * @return the live offer, or null when it or its page no longer allows this buyer
     */
    private CatalogItem resolveRecentPurchase(int itemId) {
        CatalogItem remembered = this.client.getUser().getUserStats().getRecentPurchase(itemId);
        if (remembered == null) return null;

        CatalogManager catalogManager = this.environment.getCatalogManager();
        CatalogItem live = catalogManager.getCatalogItem(remembered.getId());
        if (live == null) return null;

        CatalogPage offerPage = catalogManager.getCatalogPage(live.getPageId());
        if (!CatalogPageAccessPolicy.canAccess(
                offerPage,
                this.client.getUser().getUserInfo().getRank().getId(),
                this.client.getUser().getUserStats().hasActiveClub())) {
            LOGGER.warn(
                    "Purchase refused for user {}: recent offer {} lives on page {}, which they may not use",
                    this.buyerId(),
                    itemId,
                    live.getPageId());
            return null;
        }

        return live;
    }

    /**
     * Refuses a bot when the buyer's bot inventory is full, and a pet when their pet inventory is full or the name,
     * race and colour they sent are not a valid pet.
     */
    private boolean companionLimitsRefuse(CatalogItem item, String extraData) {
        boolean itemHasBot = false;
        boolean itemHasPet = false;

        if (item != null) {
            for (Item baseItem : item.getBaseItems()) {
                if (baseItem == null) continue;
                if (Item.isBot(baseItem)) itemHasBot = true;
                if (Item.isPet(baseItem)) itemHasPet = true;
            }
        }

        if (itemHasBot
                && !this.client.getUser().hasPermission(Permission.ACC_UNLIMITED_BOTS)
                && this.client
                                .getUser()
                                .getInventory()
                                .getBotsComponent()
                                .getBots()
                                .size()
                        >= BotManager.MAXIMUM_BOT_INVENTORY_SIZE) {
            this.client
                    .getUser()
                    .alert(this.texts
                            .getValue("error.bots.max.inventory")
                            .replace("%amount%", BotManager.MAXIMUM_BOT_INVENTORY_SIZE + ""));
            this.refuseAfterAlert();
            return true;
        }

        if (itemHasPet) {
            if (!this.client.getUser().hasPermission(Permission.ACC_UNLIMITED_PETS)
                    && this.client
                                    .getUser()
                                    .getInventory()
                                    .getPetsComponent()
                                    .getPets()
                                    .size()
                            >= PetManager.MAXIMUM_PET_INVENTORY_SIZE) {
                this.client
                        .getUser()
                        .alert(this.texts
                                .getValue("error.pets.max.inventory")
                                .replace("%amount%", PetManager.MAXIMUM_PET_INVENTORY_SIZE + ""));
                this.refuseAfterAlert();
                return true;
            }
            String[] check = extraData.split("\n");
            if ((check.length != 3)
                    || PetNameRules.check(check[0], this.client.getUser(), this.environment)
                            != PetNameErrorComposer.NAME_OK) {
                this.refusePurchase();
                return true;
            }
        }

        return false;
    }

    private boolean isClubOfferPage(CatalogPage page) {
        return page instanceof ClubBuyLayout
                || page instanceof VipBuyLayout
                || page instanceof LoyaltyVipBuyLayout
                || page instanceof BuildersClubFrontPageLayout
                || page instanceof BuildersClubAddonsLayout
                || page instanceof BuildersClubLoyaltyLayout;
    }

    private int getClubOfferWindowId(CatalogPage page) {
        if (page instanceof BuildersClubAddonsLayout) {
            return ClubOffer.WINDOW_BUILDERS_CLUB_ADDONS;
        }

        if (page instanceof BuildersClubFrontPageLayout || page instanceof BuildersClubLoyaltyLayout) {
            return ClubOffer.WINDOW_BUILDERS_CLUB;
        }

        if (page instanceof LoyaltyVipBuyLayout) {
            return ClubOffer.WINDOW_LOYALTY_VIP;
        }

        if (page instanceof ClubBuyLayout) {
            return ClubOffer.WINDOW_CLUB_BUY;
        }

        return ClubOffer.WINDOW_CLUB;
    }

    /**
     * Ends a purchase the client is waiting for with purchase-not-allowed; without a reply its purchase stays busy
     * until the client gives up on its own.
     */
    /** For a buyer who has just been told why. */
    private void refuseAfterAlert() {
        this.client.sendResponse(new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ALREADY_TOLD));
    }

    private void refusePurchase() {
        this.client.sendResponse(new AlertPurchaseUnavailableComposer(AlertPurchaseUnavailableComposer.ILLEGAL));
    }

    /** For refusal logs only; never throws on a half-initialised client. */
    private int buyerId() {
        return this.client.getUser() != null && this.client.getUser().getUserInfo() != null
                ? this.client.getUser().getUserInfo().getId()
                : 0;
    }
}
