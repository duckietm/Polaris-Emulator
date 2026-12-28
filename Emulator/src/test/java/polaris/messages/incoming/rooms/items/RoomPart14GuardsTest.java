package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Chat bubbles, jukebox discs, hand items, rented and Builders Club furni, mannequin names and the recycler. */
class RoomPart14GuardsTest {

    private static String flat(String path) throws Exception {
        return Files.readString(Path.of(path)).replaceAll("\\s+", " ");
    }

    @Test
    void aChatMessageAsksTheBubbleChooserRule() throws Exception {
        String source = flat("src/main/java/polaris/hotel/rooms/RoomChatMessage.java");

        assertTrue(
                source.contains("if (!ChangeChatBubbleEvent.canUse(message.client.getUser(), this.bubble.getType())) {"
                        + " this.bubble = RoomChatMessageBubbles.NORMAL; }"));
        assertFalse(source.contains("ChatStyleRepository.isPurchasable"));
    }

    @Test
    void aDiscWithoutItsSongStillLeavesTheJukebox() throws Exception {
        String source = flat("src/main/java/polaris/hotel/rooms/TraxManager.java");
        int start = source.indexOf("public synchronized void removeSong(int itemId)");
        String remove = source.substring(start, source.indexOf("this.room.sendComposer", start));

        assertTrue(remove.contains("if (track != null) { this.totalLength -= track.getLength(); }"));
        assertFalse(remove.contains(".getSoundTrack(musicDisc.getSongId()) .getLength()"));
    }

    @Test
    void aHandItemIsOnlyGivenWhenTheWalkArrives() throws Exception {
        String user = flat("src/main/java/polaris/messages/incoming/rooms/users/RoomUserGiveHandItemEvent.java");
        String pet = flat("src/main/java/polaris/messages/incoming/rooms/pets/RoomUserGiveHandItemPetEvent.java");

        assertTrue(user.contains("executable, new ArrayList<>()));"));
        assertFalse(user.contains("executable, executable"));
        assertTrue(pet.contains("room, executable, new ArrayList<>()));"));
        assertFalse(pet.contains("executable, executable"));
    }

    @Test
    void rentedAndBuildersClubFurniAreNotUsedUp() throws Exception {
        String clothing = flat("src/main/java/polaris/messages/incoming/rooms/items/RedeemClothingEvent.java");
        String box = flat("src/main/java/polaris/hotel/items/interactions/InteractionFXBox.java");

        assertTrue(clothing.contains(
                "&& !item.hasRentPeriod() && !BuildersClubRoomSupport.isTrackedItem(item.getId())) {"));
        assertTrue(box.contains("if (this.hasRentPeriod() || BuildersClubRoomSupport.isTrackedItem(this.getId())) {"));
    }

    @Test
    void anEffectBoxIsWornInTheRoomAndNotKept() throws Exception {
        String box = flat("src/main/java/polaris/hotel/items/interactions/InteractionFXBox.java");

        assertFalse(box.contains("createEffect("), "the box says: until you leave the room");
        int worn = box.indexOf("room.giveEffect(client.getUser(), effectId, -1);");
        int refused = box.indexOf("getEffectId() != effectId");
        assertTrue(worn > 0 && refused > worn && box.indexOf("this.setExtradata(\"1\");") > refused);
    }

    @Test
    void aRenamedMannequinKeepsItsLookAndGender() throws Exception {
        assertEquals(
                "F:hr-100.ch-210:Summer",
                MannequinSaveNameEvent.renamedExtradata("F:hr-100.ch-210:Old", "M", "hd-180", "Summer"));
        assertEquals(
                "M:ch-210:Summer",
                MannequinSaveNameEvent.renamedExtradata("", "M", "hr-1.hd-180.ch-210", "Summer"),
                "no head or hair of the renamer");
        assertEquals("M:ch-210:Summer", MannequinSaveNameEvent.renamedExtradata(null, "M", "ch-210", "Summer"));

        String source = flat("src/main/java/polaris/messages/incoming/rooms/items/MannequinSaveNameEvent.java");
        assertTrue(source.contains(".replace(\":\", \"\")"), "a ':' in the name would split the extradata");
    }

    @Test
    void theRecyclerTakesItsDucketsBeforeTheExchange() throws Exception {
        String source = flat("src/main/java/polaris/messages/incoming/catalog/recycler/RecycleEvent.java");

        int debit = source.indexOf(".tryTakePoints( RecyclerRules.DUCKETS, cost,");
        int exchange = source.indexOf(".handleRecycle(");
        assertTrue(debit > 0 && debit < exchange, "the Duckets go before the furni are exchanged");
        assertFalse(source.contains("givePoints(RecyclerRules.DUCKETS, -cost"));
        assertTrue(
                source.contains(
                        "if (charged) { this.client.getUser().givePoints(RecyclerRules.DUCKETS, cost, \"recycler.refund\"); }"));
    }
}
