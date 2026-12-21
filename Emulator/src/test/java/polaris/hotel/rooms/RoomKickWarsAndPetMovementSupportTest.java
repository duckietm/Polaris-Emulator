package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;

/** The Kick Wars switch (conf_kickwars_enable) and the pet movement disabler (conf_pet_movement_disable). */
class RoomKickWarsAndPetMovementSupportTest {

    private static final int OWNER = 1;
    private static final int VISITOR = 3;

    @Test
    void kickWarsLetsEveryoneKickWhileItIsOn() {
        Room on = room(Set.of(item("conf_kickwars_enable", "1")), 0);
        Room off = room(Set.of(item("conf_kickwars_enable", "0")), 0);

        assertTrue(RoomKickWarsSupport.isActive(on));
        assertEquals(RoomRightsManager.MODERATION_EVERYONE, RoomKickWarsSupport.effectiveKickOption(on));
        assertTrue(rights(on).canKick(user(VISITOR)));

        assertFalse(RoomKickWarsSupport.isActive(off));
        assertEquals(0, RoomKickWarsSupport.effectiveKickOption(off), "the saved option applies again");
        assertFalse(rights(off).canKick(user(VISITOR)));
    }

    @Test
    void kickWarsNeverLowersTheSavedOption() {
        Room room = room(Set.of(), 2);

        assertEquals(2, RoomKickWarsSupport.effectiveKickOption(room));
        assertEquals(0, RoomKickWarsSupport.effectiveKickOption(null));
    }

    @Test
    void theRoomDataCarriesTheKickOptionTheRoomActsOn() throws Exception {
        String data = source("src/main/java/polaris/messages/outgoing/rooms/RoomDataComposer.java");
        String settings = source("src/main/java/polaris/messages/outgoing/rooms/RoomSettingsComposer.java");

        assertTrue(data.contains("appendInt(RoomKickWarsSupport.effectiveKickOption(this.room))"));
        // The settings window keeps showing (and saving) the owner's own choice.
        assertTrue(settings.contains("appendInt(this.room.getKickOption())"));
    }

    @Test
    void petMovementDisablerOnlyCountsWhenSwitchedOn() {
        assertTrue(RoomPetMovementDisableSupport.isActive(room(Set.of(item("conf_pet_movement_disable", "1")), 0)));
        assertFalse(RoomPetMovementDisableSupport.isActive(room(Set.of(item("conf_pet_movement_disable", "0")), 0)));
        assertFalse(RoomPetMovementDisableSupport.isActive(room(Set.of(item("conf_kickwars_enable", "1")), 0)));
        assertFalse(RoomPetMovementDisableSupport.isActive(null));
        assertTrue(RoomPetMovementDisableSupport.isControllerItem(item("CONF_PET_MOVEMENT_DISABLE", "0")));
    }

    @Test
    void everyWanderingPathAsksTheDisabler() throws Exception {
        String pet = source("src/main/java/polaris/hotel/pets/Pet.java");
        String behavior = source("src/main/java/polaris/hotel/pets/PetBehaviorManager.java");

        assertEquals(2, count(pet, "RoomPetMovementDisableSupport.isActive(this.room)"));
        assertEquals(1, count(behavior, "RoomPetMovementDisableSupport.isActive(this.pet.getRoom())"));
    }

    private static int count(String text, String needle) {
        int count = 0;
        for (int index = text.indexOf(needle); index >= 0; index = text.indexOf(needle, index + 1)) count++;
        return count;
    }

    private static String source(String path) throws Exception {
        return Files.readString(Path.of(path), StandardCharsets.UTF_8);
    }

    private static RoomRightsManager rights(Room room) {
        return new RoomRightsManager(room, IntArrayList.of(), new Int2ObjectOpenHashMap<>(), new Int2IntOpenHashMap());
    }

    private static User user(int id) {
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    private static Room room(Set<UserItem> floorItems, int kickOption) {
        Room room = mock(Room.class);
        when(room.getOwnerId()).thenReturn(OWNER);
        when(room.getKickOption()).thenReturn(kickOption);
        when(room.getFloorItems()).thenReturn(floorItems);
        return room;
    }

    private static UserItem item(String interactionName, String extradata) {
        UserItem item = mock(UserItem.class);
        Item baseItem = mock(Item.class);
        when(item.getBaseItem()).thenReturn(baseItem);
        when(item.getExtradata()).thenReturn(extradata);
        when(baseItem.getType()).thenReturn(FurnitureType.FLOOR);
        when(baseItem.getInteractionType()).thenReturn(new ItemInteraction(interactionName, UserItem.class));
        return item;
    }
}
