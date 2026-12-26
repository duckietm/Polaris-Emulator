package polaris.hotel.items.interactions.pets;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.Item;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetManager;
import polaris.hotel.pets.PetNameRules;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.pets.RideablePet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.rooms.pets.PetPlaceEvent;
import polaris.messages.outgoing.catalog.PetNameErrorComposer;
import polaris.messages.outgoing.rooms.pets.PetPackageNameValidationComposer;
import polaris.messages.outgoing.rooms.pets.breeding.NestBreedingSuccessComposer;
import polaris.messages.outgoing.rooms.pets.breeding.PetBreedingFailedComposer;
import polaris.messages.outgoing.rooms.pets.breeding.PetBreedingResultComposer;
import polaris.threading.runnables.QueryDeleteUserItem;

public class InteractionPetBreedingNest extends UserItem {
    public Pet petOne = null;
    public Pet petTwo = null;

    /** Set once, by the confirmation that actually starts breeding this nest. */
    private final java.util.concurrent.atomic.AtomicBoolean breeding =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    public InteractionPetBreedingNest(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionPetBreedingNest(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        Pet pet = room.getPet(roomUnit);
        if (pet == null) return false;
        // Don't let ridden pets enter breeding nest
        if (pet instanceof RideablePet rideablePet && rideablePet.getRider() != null) return false;
        return !this.boxFull();
    }

    @Override
    public boolean isWalkable() {
        return true;
    }

    @Override
    public void serializeExtradata(ServerMessage serverMessage) {
        serverMessage.appendInt((this.isLimited() ? 256 : 0));
        serverMessage.appendString(this.getExtradata());

        super.serializeExtradata(serverMessage);
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        Pet pet = room.getPet(roomUnit);

        if (pet != null) {
            if (!this.boxFull()) {
                this.addPet(pet);

                if (this.boxFull()) {
                    User ownerPetOne = room.getUser(this.petOne.getUserId());
                    User ownerPetTwo = room.getUser(this.petTwo.getUserId());

                    if (ownerPetOne != null
                            && ownerPetTwo != null
                            && this.petOne.getPetData().getType()
                                    == this.petTwo.getPetData().getType()
                            && this.petOne.getPetData().getOffspringType() != -1) {
                        this.requestBreedingConfirmation(room, ownerPetOne, ownerPetTwo);
                    } else {
                        this.freePets();
                    }
                }
            }
        }
    }

    public boolean addPet(Pet pet) {
        if (this.petOne == null) {
            this.petOne = pet;
            this.petOne.getRoomUnit().setCanWalk(false);
            return true;
        } else if (this.petTwo == null && this.petOne != pet) {
            this.petTwo = pet;
            this.petTwo.getRoomUnit().setCanWalk(false);
            return true;
        }

        return false;
    }

    public boolean boxFull() {
        this.forgetGonePets();
        return this.petOne != null && this.petTwo != null;
    }

    /**
     * A parent that left the nest without walking off it (picked up, moved by someone with rights, gone with the
     * room) stays out of it: the nest stayed full for good, and breeding threw on its missing room unit after the
     * nest row was deleted, which left the nest in the room as a ghost.
     */
    private void forgetGonePets() {
        if (!this.isInNest(this.petOne)) this.petOne = null;
        if (!this.isInNest(this.petTwo)) this.petTwo = null;
    }

    private boolean isInNest(Pet pet) {
        if (pet == null) return true;

        RoomUnit unit = pet.getRoomUnit();
        Room room = pet.getRoom();
        if (unit == null || room == null || room.getId() != this.getRoomId() || room.getPet(unit) != pet) return false;

        // On or next to the nest: a pet stepping on is still on the tile before it when the nest takes it in.
        RoomTile tile = unit.getCurrentLocation();
        return tile != null && Math.abs(tile.x - this.getX()) <= 1 && Math.abs(tile.y - this.getY()) <= 1;
    }

    @Override
    public void onWalkOff(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        if (this.petOne != null && this.petOne.getRoomUnit() == roomUnit) this.petOne = null;
        if (this.petTwo != null && this.petTwo.getRoomUnit() == roomUnit) this.petTwo = null;

        this.setExtradata("0");
        room.updateItem(this);
    }

    /** Picked up while it asked the owners to confirm: the pets it held could not walk again. */
    @Override
    public void onPickUp(Room room) {
        super.onPickUp(room);
        this.freePets();
        this.setExtradata("0");
    }

    @Override
    public boolean allowWiredResetState() {
        return false;
    }

    /**
     * Allow pets to walk onto this tile even if another pet is already on it.
     * This is required because breeding nests are 1x1 and need 2 pets to breed.
     */
    @Override
    public boolean canOverrideTile(RoomUnit unit, Room room, RoomTile tile) {
        // Only allow override for pets when the box isn't full yet
        if (unit.getRoomUnitType() == RoomUnitType.PET && !this.boxFull()) {
            Pet pet = room.getPet(unit);
            if (pet != null) {
                // Make sure it's the right pet type for this nest
                if (pet.getPetData() != null && pet.getPetData().getOffspringType() != -1) {
                    return true;
                }
            }
        }
        return false;
    }

    public void stopBreeding(User user) {
        // Breeding started: the nest's row is gone and it leaves by itself. Setting it back to "0" let the nest's owner
        // pick up the deleted nest.
        if (this.breeding.get()) return;

        this.setExtradata("0");
        user.getUserInfo().getCurrentRoom().updateItem(this);

        /* Official `ConfirmBreedingResult` code 0: close the naming dialog, for both owners. */
        user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_OK));
        User ownerOne = otherOwner(this.petOne, user);
        User ownerTwo = otherOwner(this.petTwo, user);
        if (ownerOne != null) {
            ownerOne.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_OK));
        }
        if (ownerTwo != null && ownerTwo != ownerOne) {
            ownerTwo.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_OK));
        }

        if (this.petOne != null) {
            user.getClient()
                    .sendResponse(new PetPackageNameValidationComposer(
                            this.getId(), PetPackageNameValidationComposer.CLOSE_WIDGET, ""));
        }
        if (this.petTwo != null && this.petTwo.getUserId() != user.getUserInfo().getId()) {
            User owner = this.petTwo.getRoom() != null ? this.petTwo.getRoom().getUser(this.petTwo.getUserId()) : null;
            if (owner != null && owner.getClient() != null) {
                owner.getClient()
                        .sendResponse(new PetPackageNameValidationComposer(
                                this.getId(), PetPackageNameValidationComposer.CLOSE_WIDGET, ""));
            }
        }

        this.freePets();
    }

    /** The owner of a parent in the nest when that is not {@code user} and they are still in the room. */
    private static User otherOwner(Pet pet, User user) {
        if (pet == null
                || pet.getRoom() == null
                || pet.getUserId() == user.getUserInfo().getId()) return null;

        User owner = pet.getRoom().getUser(pet.getUserId());

        return owner != null && owner.getClient() != null ? owner : null;
    }

    private void freePets() {
        if (this.petOne != null) {
            if (this.petOne.getRoomUnit() != null) this.petOne.getRoomUnit().setCanWalk(true);
            this.petOne.setTask(PetTasks.FREE);
            this.petOne = null;
        }

        if (this.petTwo != null) {
            if (this.petTwo.getRoomUnit() != null) this.petTwo.getRoomUnit().setCanWalk(true);
            this.petTwo.setTask(PetTasks.FREE);
            this.petTwo = null;
        }
    }

    /**
     * Official {@code ConfirmBreedingRequest} (AIR 13, header 634 here): a full
     * nest does not breed on its own - both owners get the confirmation dialog
     * with the two parents, the four rarity buckets and their odds, and the
     * offspring only exists once someone names it
     * ({@code ConfirmPetBreedingEvent}).
     */
    private void requestBreedingConfirmation(Room room, User ownerPetOne, User ownerPetTwo) {
        this.setExtradata("1");
        room.updateItem(this);

        PetBreedingResultComposer request = new PetBreedingResultComposer(
                this.getId(),
                this.petOne.getPetData().getOffspringType(),
                this.petOne,
                ownerPetOne.getUserInfo().getUsername(),
                this.petTwo,
                ownerPetTwo.getUserInfo().getUsername());

        ownerPetOne.getClient().sendResponse(request);

        if (ownerPetTwo != ownerPetOne) {
            ownerPetTwo.getClient().sendResponse(request);
        }
    }

    /**
     * Official {@code ConfirmBreedingResult} (AIR 13, header 1625 here): the
     * codes {@code AvatarInfoWidget} turns into an alert - 0 closes the dialog,
     * 1 is "the nest is gone", 2 is "the pets are gone", 3 is "that name is not
     * allowed" and re-enables the naming dialog.
     */
    public static final int CONFIRM_RESULT_OK = 0;

    public static final int CONFIRM_RESULT_NO_NEST = 1;
    public static final int CONFIRM_RESULT_PETS_MISSING = 2;
    public static final int CONFIRM_RESULT_NAME_INVALID = 3;

    public void breed(User user, String name, int petOneId, int petTwoId) {
        // Guard before the destructive delete below: a crafted packet can call
        // this on a nest that isn't full, which would delete the nest furni and
        // then NPE on petOne/petTwo in the async runnable (losing the furni).
        if (user == null || user.getUserInfo().getCurrentRoom() == null) {
            return;
        }

        this.forgetGonePets();

        if (this.petOne == null || this.petTwo == null) {
            user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_PETS_MISSING));
            return;
        }

        if (this.petOne.getId() != petOneId && this.petOne.getId() != petTwoId) {
            user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_PETS_MISSING));
            return;
        }

        // Only the two owners are asked to confirm (requestBreedingConfirmation sends
        // the dialog to them alone): without this, any visitor who saw a full nest
        // could confirm it, be handed the offspring and destroy the nest furni.
        int confirmingUserId = user.getUserInfo().getId();
        if (this.petOne.getUserId() != confirmingUserId && this.petTwo.getUserId() != confirmingUserId) {
            user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_PETS_MISSING));
            return;
        }

        // "1" is the state requestBreedingConfirmation put the nest in. Anything else
        // means nobody was asked, or breeding already started.
        if (!"1".equals(this.getExtradata())) {
            user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_NO_NEST));
            return;
        }

        String trimmedName = name == null ? "" : name.trim();
        GameEnvironment environment = Emulator.getGameEnvironment();
        if (PetNameRules.check(trimmedName, user, environment) != PetNameErrorComposer.NAME_OK) {
            user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_NAME_INVALID));
            return;
        }

        // The parents are only released by the runnable 2 seconds from now, so a
        // second confirmation inside that window used to pass every check above
        // again: another offspring, and a second delete of the same nest row.
        if (!this.breeding.compareAndSet(false, true)) {
            return;
        }

        user.getClient().sendResponse(new PetBreedingFailedComposer(this.getId(), CONFIRM_RESULT_OK));

        Emulator.getThreading().runPersistence(new QueryDeleteUserItem(this.getId()));

        this.setExtradata("2");
        // The room of the confirmation: the user may have left it by the time the offspring is born.
        Room room = user.getUserInfo().getCurrentRoom();
        room.updateItem(this);

        final String offspringName = trimmedName;
        UserItem box = this;
        Pet petOne = this.petOne;
        Pet petTwo = this.petTwo;
        Emulator.getThreading()
                .run(
                        () -> {
                            Pet offspring;
                            // The parents walk again and the nest leaves the room whatever happens below:
                            // leaving the room inside these 2 seconds used to throw before both, so the
                            // parents stood still and the deleted nest stayed in the room, never usable again.
                            try {
                                offspring = environment
                                        .getPetManager()
                                        .createPet(
                                                petOne.getPetData().getOffspringType(),
                                                (int) Math.min(
                                                        Math.round(Math.max(
                                                                1d,
                                                                PetManager.getNormalDistributionForBreeding(
                                                                                petOne.getLevel(), petTwo.getLevel())
                                                                        .sample())),
                                                        20),
                                                offspringName,
                                                user.getClient());

                                if (offspring != null) {
                                    if (user.getUserInfo().getCurrentRoom() == room
                                            && !PetPlaceEvent.isFullFor(room, user)) {
                                        room.placePet(offspring, box.getX(), box.getY(), box.getZ(), box.getRotation());
                                        offspring.needsUpdate = true;
                                        offspring.run();
                                    } else if (user.getClient() != null) {
                                        // The owner has gone, or the room holds no more pets: the offspring waits
                                        // in their inventory (an owner who logged out finds it there on the next
                                        // login).
                                        user.addPet(offspring);
                                    }
                                }
                            } finally {
                                InteractionPetBreedingNest.this.freePets();
                                room.removeUserItem(box);
                            }

                            if (offspring == null || user.getClient() == null) return;

                            // Official `NestBreedingSuccess`: the success dialog needs the
                            // offspring and the rarity bucket its breed landed in.
                            user.getClient()
                                    .sendResponse(new NestBreedingSuccessComposer(
                                            offspring.getId(),
                                            environment.getPetManager().getRarityForOffspring(offspring)));

                            if (box.getBaseItem().getName().startsWith("pet_breeding_")) {
                                String boxType = box.getBaseItem().getName().replace("pet_breeding_", "");
                                String achievement =
                                        boxType.substring(0, 1).toUpperCase() + boxType.substring(1) + "Breeder";
                                AchievementManager.progressAchievement(
                                        user,
                                        environment.getAchievementManager().getAchievement(achievement));
                            }
                        },
                        2000);
    }
}
