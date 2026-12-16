package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Furni that pay out (crackables, mystery boxes, breeding nests, marketplace offers) are claimed before they pay. */
class ItemPayoutClaimsContractTest {
    private static String source(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path));
    }

    @Test
    void aSubscriptionBoxPaysItsSubscriptionWithTheRewardNotOnTheLastClick() throws Exception {
        String crackable = source("hotel/items/interactions/InteractionCrackable.java");
        String explode = source("threading/runnables/CrackableExplode.java");

        assertFalse(crackable.contains("createSubscription("), "the click no longer gives the subscription");
        int crack = explode.indexOf("itemManager.crackInTransaction(");
        int failed = explode.indexOf("return;", explode.indexOf("catch (SQLException e)", crack));
        int subscription = explode.indexOf("giveSubscription(", failed);
        int definition = explode.indexOf("static void giveSubscription(");
        assertTrue(
                crack > -1 && failed > crack && subscription > failed && definition > subscription,
                "paid once used up");
    }

    @Test
    void crackedBoxesAndBreedingNestsAreNotPickedUp() throws Exception {
        String pickUp = source("hotel/rooms/RoomItemOwnershipService.java");
        String nest = source("hotel/items/interactions/pets/InteractionPetBreedingNest.java");

        int guard = pickUp.indexOf("item instanceof InteractionCrackable crackable && crackable.cracked");
        int nestGuard =
                pickUp.indexOf("item instanceof InteractionPetBreedingNest && \"2\".equals(item.getExtradata())");
        int removal = pickUp.indexOf("this.room.removeUserItem(item.getId());", guard);
        assertTrue(guard > -1 && nestGuard > guard && removal > nestGuard, "refused before the item leaves the room");

        int onPickUp = nest.indexOf("public void onPickUp(Room room) {");
        assertTrue(
                onPickUp > -1 && nest.indexOf("this.freePets();", onPickUp) > onPickUp,
                "a picked-up nest frees its pets");
    }

    @Test
    void aMysteryBoxAndItsKeyAreClaimedBeforeThePrizes() throws Exception {
        String manager = source("hotel/items/interactions/mysterybox/MysteryBoxManager.java");

        int wait = manager.indexOf("if (!this.waits.remove(wait.boxItemId(), wait)) return;");
        int box = manager.indexOf("if (!room.claimItem(box)) {", wait);
        int key = manager.indexOf("if (!room.claimItem(key)) {", box);
        int putBack = manager.indexOf("room.addUserItem(box);", key);
        int prize = manager.indexOf("prizes.award(", key);
        assertTrue(wait > -1 && box > wait && key > box && putBack > key && prize > putBack);
    }

    @Test
    void aMarketplaceItemIsListedTogetherWithItsOffer() throws Exception {
        String market = source("hotel/catalog/marketplace/MarketPlace.java");
        String offer = source("hotel/catalog/marketplace/MarketPlaceOffer.java");

        assertTrue(market.contains(
                "new MarketPlaceOffer(event.item, event.price, client.getUser(), nft, recipientId, true);"));
        int insert = offer.indexOf("INSERT INTO marketplace_items");
        int list = offer.indexOf("connection.prepareStatement(MarketPlaceOffer.LIST_ITEM)", insert);
        int commit = offer.indexOf("connection.commit();", list);
        assertTrue(insert > -1 && list > insert && commit > list, "offer and listed item are one transaction");
        assertFalse(market.contains("item.needsUpdate(true);\n        Emulator.getThreading().run(item);"));
    }

    @Test
    void theSaddleStaysOnWhileTheHorseIsRidden() throws Exception {
        String saddle = source("messages/incoming/rooms/pets/HorseRemoveSaddleEvent.java");

        assertTrue(saddle.contains("if (!horse.hasSaddle() || horse.getRider() != null) return;"));
    }
}
