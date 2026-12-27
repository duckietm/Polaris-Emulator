package polaris.hotel.pets.actions;

import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.Strings;
import polaris.hotel.items.interactions.pets.InteractionPetBreedingNest;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetAction;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.pets.PetVocalsType;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.pets.breeding.PetBreedingStartFailedComposer;

public class ActionBreed extends PetAction {
    public ActionBreed() {
        super(PetTasks.BREED, true);
    }

    @Override
    public boolean apply(Pet pet, User user, String[] data) {
        // Only the owner sends a pet to breed: anyone in the room could walk someone else's pet into a nest, breed it
        // with their own and take the offspring (rolled from the other pet's level).
        if (user == null || pet.getUserId() != user.getUserInfo().getId()) return false;

        List<InteractionPetBreedingNest> nests = new ArrayList<>();
        for (UserItem item : pet.getRoom().getRoomSpecialTypes().getItemsOfType(InteractionPetBreedingNest.class)) {
            nests.add((InteractionPetBreedingNest) item);
        }

        List<InteractionPetBreedingNest> suitable = nests.stream()
                .filter(nest -> Strings.CI.contains(
                        nest.getBaseItem().getName(), pet.getPetData().getName()))
                .toList();
        InteractionPetBreedingNest free =
                suitable.stream().filter(nest -> !nest.boxFull()).findFirst().orElse(null);

        if (nests.isEmpty()) return refuse(user, PetBreedingStartFailedComposer.NO_NESTS);
        if (nests.stream().anyMatch(nest -> nest.petOne == pet || nest.petTwo == pet)) {
            return refuse(user, PetBreedingStartFailedComposer.ALREADY_IN_NEST);
        }
        if (suitable.isEmpty()) return refuse(user, PetBreedingStartFailedComposer.NO_SUITABLE_NESTS);
        if (free == null) return refuse(user, PetBreedingStartFailedComposer.NEST_FULL);

        RoomTile tile = pet.getRoom().getLayout().getTile(free.getX(), free.getY());
        pet.getRoomUnit().setGoalLocation(tile);
        /* A goal without a route is given up at once, so the unit then heads for another tile. */
        if (tile != null && !tile.equals(pet.getRoomUnit().getGoal())) {
            return refuse(user, PetBreedingStartFailedComposer.NO_PATH_TO_NEST);
        }

        pet.say(pet.getPetData().randomVocal(PetVocalsType.GENERIC_HAPPY));
        return true;
    }

    /** The pet has no energy left for the breed command; only its owner is told. */
    public static void refuseTired(Pet pet, User user) {
        if (user != null && pet.getUserId() == user.getUserInfo().getId()) {
            refuse(user, PetBreedingStartFailedComposer.TOO_TIRED);
        }
    }

    private static boolean refuse(User user, int reason) {
        user.getClient().sendResponse(new PetBreedingStartFailedComposer(reason));
        return false;
    }
}
