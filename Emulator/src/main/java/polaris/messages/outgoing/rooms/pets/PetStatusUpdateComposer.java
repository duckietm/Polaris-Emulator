package polaris.messages.outgoing.rooms.pets;

import polaris.hotel.pets.MonsterplantPet;
import polaris.hotel.pets.Pet;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class PetStatusUpdateComposer extends MessageComposer {
    private final Pet pet;

    public PetStatusUpdateComposer(Pet pet) {
        this.pet = pet;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PetStatusUpdateComposer);
        this.response.appendInt(this.pet.getRoomUnit().getId());
        // The pet id (AIR PetStatusUpdateMessageParser); the ride flag sent here was read as the pet id.
        this.response.appendInt(this.pet.getId());
        this.response.appendBoolean((this.pet instanceof MonsterplantPet plant && plant.breedable())); // unknown 1
        this.response.appendBoolean((this.pet instanceof MonsterplantPet plant && !plant.isFullyGrown()));
        this.response.appendBoolean(this.pet instanceof MonsterplantPet plant && plant.isDead()); // State Grown
        this.response.appendBoolean(this.pet instanceof MonsterplantPet plant && plant.isPubliclyBreedable());
        return this.response;
    }

    public Pet getPet() {
        return pet;
    }
}
