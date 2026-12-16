package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Monster plants, rent offers, rented consumables, the soundboard, the wheel, riding and guardian votes. */
class RoomPart15GuardsTest {

    private static String flat(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path)).replaceAll("\\s+", " ");
    }

    @Test
    void aDeadMonsterPlantIsNotTreatedBackToLife() throws Exception {
        String plant = flat("hotel/pets/MonsterplantPet.java");
        int start = plant.indexOf("private boolean mayScratch() {");

        assertTrue(plant.indexOf("if (this.isDead()) { return false; }", start) > start);
        assertTrue(plant.indexOf("if (this.isDead()) { return false; }", start) < plant.indexOf("getEnergy();", start));
    }

    @Test
    void anExtensionOrBuyOutOnlyUsesOffersTheRenterMayBuy() throws Exception {
        String manager = flat("hotel/items/rentable/RentableFurnitureManager.java");
        String quote = flat("messages/incoming/rooms/items/rentable/GetRentOrBuyoutOfferEvent.java");

        assertTrue(manager.contains(
                "if (user != null && !CatalogPageAccessPolicy.canAccess(page, rank, club)) { continue; }"));
        assertTrue(manager.contains("(user != null && offer.isClubOnly() && !club)"));
        assertTrue(manager.contains("findOffer(item.getBaseItem(), !buyout, user);"));
        assertTrue(quote.contains("RentableFurnitureManager.findOffer(baseItem, !buyout, this.client.getUser());"));
        // The public two-argument lookup plugins may call stays.
        assertTrue(manager.contains("public static CatalogItem findOffer(Item baseItem, boolean rentOffer) {"));
    }

    @Test
    void rentedConsumablesAreNotUsedUp() throws Exception {
        String seed = flat("messages/incoming/rooms/items/ToggleFloorItemEvent.java");
        String box = flat("hotel/items/interactions/mysterybox/MysteryBoxManager.java");
        String disc = flat("messages/incoming/rooms/items/jukebox/JukeBoxAddSoundTrackEvent.java");

        int seedBranch = seed.indexOf("item instanceof InteractionMonsterPlantSeed");
        assertTrue(seed.indexOf("if (item.hasRentPeriod()) { return; }", seedBranch) > seedBranch);
        assertTrue(seed.indexOf("if (item.hasRentPeriod()) { return; }", seedBranch)
                < seed.indexOf("room.claimItem(item)", seedBranch));
        assertTrue(box.contains("if (box.getUserId() != owner || box.hasRentPeriod()) return;"));
        assertTrue(box.contains("if (item.getUserId() == boxOwnerId || item.hasRentPeriod()) continue;"));
        assertTrue(disc.contains("item.getRoomId() == 0 && !item.hasRentPeriod()"));
    }

    @Test
    void aMutedPlayerCannotPlayTheSoundboard() throws Exception {
        String source = flat("messages/incoming/soundboard/SoundboardPlayEvent.java");
        int gate = source.indexOf("user.getRoomUnit() == null || !user.getUserStats().allowTalk()");

        assertTrue(gate > 0);
        assertTrue(source.indexOf("(room.isMuted(user) || room.isMuted() && !room.hasRights(user))", gate) > gate);
        assertTrue(gate < source.indexOf(".tryPlay("), "the gate comes before a cooldown is spent");
    }

    @Test
    void aWheelStateThatCouldNotBeReadIsNeverWrittenOverTheRow() throws Exception {
        String source = flat("hotel/wheel/WheelManager.java");
        int failed = source.indexOf("LOGGER.error(\"Failed to read wheel state for user {}\", userId, e);");

        assertTrue(source.indexOf("unread.unread = true; return unread; }", failed) > failed);
        assertTrue(source.contains("if (state.unread || state.extraSpins >= MAX_EXTRA_SPINS) return false;"));
    }

    @Test
    void aClosedHorseIsCheckedAgainWhenTheRiderArrives() throws Exception {
        String source = flat("threading/runnables/RoomUnitRidePet.java");

        assertTrue(source.contains("(!pet.anyoneCanRide() && user.getUserInfo().getId() != pet.getUserId())"));
        assertTrue(source.indexOf("pet.anyoneCanRide()") < source.indexOf("pet.claimRider(user)"));
    }

    @Test
    void anUnknownGuardianVoteIsNotCounted() throws Exception {
        String source = flat("messages/incoming/guardians/GuardianVoteEvent.java");

        assertTrue(source.contains("LOGGER.error(\"Uknown vote type: {}\", voteType); return; }"));
        assertFalse(source.contains("voteType); } ticket.vote"));
    }
}
