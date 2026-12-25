package polaris.messages.outgoing.rooms.pets;

import java.util.Collection;
import java.util.Collections;
import polaris.hotel.pets.HorsePet;
import polaris.hotel.pets.HorseSaddle;
import polaris.hotel.pets.IPetLook;
import polaris.hotel.pets.MonsterplantPet;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.RideablePet;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class RoomPetComposer extends MessageComposer {
    private final Collection<Pet> pets;

    public RoomPetComposer(Pet pet) {
        this.pets = Collections.singletonList(pet);
    }

    public RoomPetComposer(Collection<Pet> pets) {
        this.pets = pets;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.RoomUsersComposer);
        this.response.appendInt(this.pets.size());
        for (Pet pet : this.pets) {
            this.serializePet(pet);
        }
        return this.response;
    }

    /** The saddle a horse wears, as the last part of its figure text. */
    private static String saddlePart(HorsePet horse) {
        HorseSaddle saddle = horse.saddle();
        return " " + HorseSaddle.LAYER + " " + saddle.partId() + " " + saddle.paletteId();
    }

    private void serializePet(Pet pet) {
        this.response.appendInt(pet.getId());
        this.response.appendString(pet.getName());
        this.response.appendString("");
        this.response.appendInt(0);
        this.response.appendInt(0);
        this.response.appendInt(0);
        this.response.appendInt(0);
        if (pet instanceof IPetLook look) {
            this.response.appendString(look.getLook());
        } else {
            this.response.appendString(pet.getPetData().getType() + " " + pet.getRace() + " " + pet.getColor() + " "
                    + ((pet instanceof HorsePet horsePet
                            ? (horsePet.hasSaddle() ? "3" : "2") + " 2 " + horsePet.getHairStyle() + " "
                                    + horsePet.getHairColor() + " 3 " + horsePet.getHairStyle() + " "
                                    + horsePet.getHairColor()
                                    + (horsePet.hasSaddle() ? saddlePart(horsePet) : "")
                            : pet instanceof MonsterplantPet plant
                                    ? (plant.look.isEmpty() ? "2 1 8 6 0 -1 -1" : plant.look)
                                    : "2 2 -1 0 3 -1 0")));
        }
        this.response.appendInt(pet.getRoomUnit().getId());
        this.response.appendInt(pet.getRoomUnit().getX());
        this.response.appendInt(pet.getRoomUnit().getY());
        this.response.appendString(pet.getRoomUnit().getZ() + "");
        // The body direction, as for users: a pet no longer faces the wall for players who enter the room.
        this.response.appendInt(
                pet.getRoomUnit().getBodyRotation() != null
                        ? pet.getRoomUnit().getBodyRotation().getValue()
                        : 0);
        this.response.appendInt(2);
        this.response.appendInt(pet.getPetData().getType());
        this.response.appendInt(pet.getUserId());
        this.response.appendString(pet.getRoom().getFurniOwnerNames().get(pet.getUserId()));
        this.response.appendInt(pet instanceof MonsterplantPet plant ? plant.getRarity() : 1);
        this.response.appendBoolean(pet instanceof RideablePet rideable && rideable.hasSaddle());
        this.response.appendBoolean(pet instanceof RideablePet rideable && rideable.getRider() != null); // isRiding
        this.response.appendBoolean((pet instanceof MonsterplantPet plant && plant.breedable())); // Has breeasasd//
        this.response.appendBoolean(!(pet instanceof MonsterplantPet plant && plant.isFullyGrown())); // unknown 1
        this.response.appendBoolean(pet instanceof MonsterplantPet plant && plant.isDead()); // Can revive
        this.response.appendBoolean(pet instanceof MonsterplantPet plant
                && plant.isPubliclyBreedable()); // Breedable checkbox //Toggle breeding permission
        this.response.appendInt(pet instanceof MonsterplantPet plant ? plant.getGrowthStage() : pet.getLevel());
        this.response.appendString("");
        this.response.appendString("unknown");
        this.response.appendInt(0);
        this.response.appendInt(0);
    }
}
