package polaris.messages.incoming.rooms.pets;

import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.pets.HorseCoat;
import polaris.hotel.pets.HorsePet;
import polaris.hotel.pets.MonsterplantPet;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.messages.outgoing.inventory.RemoveUserItemComposer;
import polaris.messages.outgoing.rooms.items.RemoveFloorItemComposer;
import polaris.messages.outgoing.rooms.pets.PetStatusUpdateComposer;
import polaris.messages.outgoing.rooms.pets.RoomPetHorseFigureComposer;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;
import polaris.threading.runnables.QueryDeleteUserItem;

public class PetUseItemEvent extends MessageHandler {
    /** Whether the product lies in the user's inventory instead of in the room. */
    private boolean fromInventory;

    /**
     * Takes the product for good, from the room or the inventory: false when it is gone meanwhile (picked up,
     * traded away, or a plugin kept it), and nothing may then be changed.
     */
    private boolean claim(Room room, UserItem item) {
        return this.fromInventory
                ? this.client.getUser().getInventory().getItemsComponent().tryRemoveUserItem(item)
                : room.claimItem(item);
    }

    /** Tells the clients the product is gone: the room for a placed one, its owner for one from the inventory. */
    private void announceTaken(Room room, UserItem item, boolean used) {
        if (this.fromInventory) {
            this.client.sendResponse(new RemoveUserItemComposer(item.getId()));
            return;
        }

        room.sendComposer(
                (used ? new RemoveFloorItemComposer(item, true) : new RemoveFloorItemComposer(item)).compose());
    }

    /** The tiles under a product that lay in the room lose its height and its blocking. */
    private void releaseTiles(Room room, UserItem item) {
        if (!this.fromInventory) freeTiles(room, item);
    }

    @Override
    public void handle() throws Exception {
        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());

        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null) return;

        UserItem item = this.client.getUser().getUserInfo().getCurrentRoom().getUserItem(itemId);

        // The official client also uses a product straight from the inventory (its "Use" button there): the id is
        // then the inventory item's, and the product is taken from the inventory instead of the room.
        if (item == null && this.client.getUser().getInventory() != null) {
            item = this.client.getUser().getInventory().getItemsComponent().getUserItem(itemId);
            this.fromInventory = item != null;
        }

        // A rented product is only lent: used on a pet it became a lasting look (and a saddle a new saddle on removal).
        if (item == null || item.hasRentPeriod()) return;

        int petId = this.packet.readInt();
        Pet pet = this.client.getUser().getUserInfo().getCurrentRoom().getPet(petId);

        if (pet == null
                || item.getUserId() != this.client.getUser().getUserInfo().getId()
                || pet.getUserId() != this.client.getUser().getUserInfo().getId()) {
            return;
        }

        if (pet instanceof HorsePet horsePet) {
            this.useOnHorse(room, item, horsePet);
        } else if (pet instanceof MonsterplantPet monsterplantPet) {
            this.useOnMonsterplant(room, item, monsterplantPet);
        }
    }

    /** A dye, hair dye, hair style or saddle changes the horse's look and is used up. */
    private void useOnHorse(Room room, UserItem item, HorsePet horse) {
        // needsUpdate also means "not saved yet": a horse that was scratched or fed carries it, and any furni used on
        // it was then taken and deleted. Only a horse item that changed the horse is used up.
        if (!isHorseItem(item)) return;

        // The item is claimed before the horse changes: a pickup that won the race keeps the item and the horse keeps
        // its look. Changing the horse first left a saddle both on the horse (where Remove Saddle makes a new one) and
        // back in the inventory.
        if (!this.claim(room, item)) return;

        int replacedSaddleId = replacedSaddle(item, horse);
        applyHorseItem(item, horse);

        Emulator.getThreading().run(horse);
        room.sendComposer(new RoomPetHorseFigureComposer(horse).compose());
        this.announceTaken(room, item, true);
        this.releaseTiles(room, item);
        item.setRoomId(0);
        items().deleteItem(item);

        this.giveSaddleBack(replacedSaddleId);
    }

    private static ItemManager items() {
        return Emulator.getGameEnvironment().getItemManager();
    }

    /**
     * The saddle a new saddle takes the place of: its furni definition id, or 0 when the item is no saddle, the
     * horse wears none, or the horse is an old one that never recorded which saddle it wears.
     */
    static int replacedSaddle(UserItem item, HorsePet horse) {
        String name = item.getBaseItem().getName().toLowerCase();
        return name.startsWith("horse_saddle") && horse.hasSaddle() ? Math.max(0, horse.getSaddleItemId()) : 0;
    }

    /** A saddle that was replaced goes back to its owner's inventory instead of being lost. */
    private void giveSaddleBack(int saddleDefinitionId) {
        if (saddleDefinitionId <= 0) return;

        Item definition = items().getItem(saddleDefinitionId);
        if (definition == null) return;

        UserItem saddle = items().createItem(this.client.getUser().getUserInfo().getId(), definition, 0, 0, "");
        if (saddle == null) return;

        this.client.getUser().getInventory().getItemsComponent().addItem(saddle);
        this.client.sendResponse(new AddUserItemComposer(saddle));
        this.client.sendResponse(new InventoryRefreshComposer());
    }

    /** Whether the furni is a horse item {@link #applyHorseItem} applies, checked without changing the horse. */
    static boolean isHorseItem(UserItem item) {
        String name = item.getBaseItem().getName().toLowerCase();

        if (name.startsWith("horse_dye") || name.startsWith("horse_hairdye") || name.startsWith("horse_hairstyle")) {
            return numberSuffix(name) != null;
        }

        return name.startsWith("horse_saddle");
    }

    /** Applies a horse item to the horse; false when the furni is not one. */
    private static boolean applyHorseItem(UserItem item, HorsePet horse) {
        String name = item.getBaseItem().getName().toLowerCase();

        // A dye, hair dye or hair style carries its number as the third part of its name; one without a readable
        // number used to throw out of the handler, now it is not a horse item.
        if (name.startsWith("horse_dye") || name.startsWith("horse_hairdye") || name.startsWith("horse_hairstyle")) {
            if (numberSuffix(name) == null) return false;
        }

        if (name.startsWith("horse_dye")) {
            // The dye changes the coat colour and leaves the breed (the marking) the horse has.
            horse.setRace(HorseCoat.dyed(horse.getRace(), numberSuffix(name)));
            horse.needsUpdate = true;
        } else if (name.startsWith("horse_hairdye")) {
            int splittedHairdye = numberSuffix(name);
            int newHairdye = 48;
            Integer described = HorseCoat.hairValue(item.getBaseItem().getCustomParams());

            if (described != null) {
                newHairdye = described;
            } else if (splittedHairdye == 0) {
                newHairdye = -1;
            } else if (splittedHairdye == 1) {
                newHairdye = 1;
            } else if (splittedHairdye >= 13 && splittedHairdye <= 17) {
                newHairdye = 68 + splittedHairdye;
            } else {
                newHairdye += splittedHairdye;
            }

            horse.setHairColor(newHairdye);
            horse.needsUpdate = true;
        } else if (name.startsWith("horse_hairstyle")) {
            int splittedHairstyle = numberSuffix(name);
            int newHairstyle = 100;
            Integer described = HorseCoat.hairValue(item.getBaseItem().getCustomParams());

            if (described != null) {
                newHairstyle = described;
            } else if (splittedHairstyle == 0) {
                newHairstyle = -1;
            } else {
                newHairstyle += splittedHairstyle;
            }

            horse.setHairStyle(newHairstyle);
            horse.needsUpdate = true;
        } else if (name.startsWith("horse_saddle")) {
            horse.hasSaddle(true);
            horse.setSaddleItemId(item.getBaseItem().getId());
            horse.needsUpdate = true;
        } else {
            return false;
        }
        return true;
    }

    private void useOnMonsterplant(Room room, UserItem item, MonsterplantPet monsterplant) {
        String name = item.getBaseItem().getName();

        if (name.equalsIgnoreCase("mnstr_revival")) {
            this.revive(room, item, monsterplant);
        } else if (name.equalsIgnoreCase("mnstr_fert")) {
            this.fertilise(room, item, monsterplant);
        } else if (name.startsWith("mnstr_rebreed")) {
            this.rebreed(room, item, monsterplant);
        }
    }

    /** A revival potion brings a dead plant back. */
    private void revive(Room room, UserItem item, MonsterplantPet monsterplant) {
        if (!monsterplant.isDead()) return;
        // Claimed before it is used: a pickup racing the use left the product in an inventory while the plant had
        // already used it.
        if (!this.claim(room, item)) return;

        // Use revive() method which properly resets hasDied flag and sets needsUpdate
        monsterplant.revive();
        monsterplant.getRoomUnit().clearStatus();
        monsterplant.getRoomUnit().setStatus(RoomUnitStatus.GESTURE, "rev");
        monsterplant.packetUpdate = true;

        // Persist to database
        Emulator.getThreading().run(monsterplant);

        this.takeUsedItem(room, item, monsterplant);
        AchievementManager.progressAchievement(
                this.client.getUser(),
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("MonsterPlantHealer"));
        monsterplant.getRoomUnit().removeStatus(RoomUnitStatus.GESTURE);
        Emulator.getThreading().runPersistence(new QueryDeleteUserItem(item.getId()));
    }

    /** A fertiliser takes a growing plant one growth time further. */
    private void fertilise(Room room, UserItem item, MonsterplantPet monsterplant) {
        if (monsterplant.isFullyGrown()) return;
        // Claimed before it is used: a pickup racing the use left the product in an inventory while the plant had
        // already used it.
        if (!this.claim(room, item)) return;

        monsterplant.setCreated(monsterplant.getCreated() - MonsterplantPet.growTime);
        monsterplant.needsUpdate = true;
        monsterplant.getRoomUnit().clearStatus();
        monsterplant.cycle();
        monsterplant.getRoomUnit().setStatus(RoomUnitStatus.GESTURE, "spd");
        monsterplant.getRoomUnit().setStatus(RoomUnitStatus.fromString("grw" + monsterplant.getGrowthStage()), "");

        // Persist to database
        Emulator.getThreading().run(monsterplant);

        this.takeUsedItem(room, item, monsterplant);
        monsterplant.getRoomUnit().removeStatus(RoomUnitStatus.GESTURE);
        monsterplant.cycle();
        Emulator.getThreading().runPersistence(new QueryDeleteUserItem(item.getId()));
    }

    /** A rebreed potion of the plant's rarity lets a grown plant that already bred breed again. */
    private void rebreed(Room room, UserItem item, MonsterplantPet monsterplant) {
        if (!monsterplant.isFullyGrown() || monsterplant.canBreed() || monsterplant.isDead()) return;

        String name = item.getBaseItem().getName();
        boolean validItem = (name.equalsIgnoreCase("mnstr_rebreed") && monsterplant.getRarity() <= 5)
                || (name.equalsIgnoreCase("mnstr_rebreed_2")
                        && monsterplant.getRarity() >= 6
                        && monsterplant.getRarity() <= 8)
                || (name.equalsIgnoreCase("mnstr_rebreed_3") && monsterplant.getRarity() >= 9);

        if (!validItem) return;
        // Claimed before it is used: a pickup racing the use left the product in an inventory while the plant had
        // already used it.
        if (!this.claim(room, item)) return;

        // setCanBreed now automatically sets needsUpdate
        monsterplant.setCanBreed(true);
        monsterplant.getRoomUnit().clearStatus();
        monsterplant.getRoomUnit().setStatus(RoomUnitStatus.GESTURE, "reb");

        // Persist to database
        Emulator.getThreading().run(monsterplant);

        this.takeUsedItem(room, item, monsterplant);
        monsterplant.getRoomUnit().removeStatus(RoomUnitStatus.GESTURE);
        Emulator.getThreading().runPersistence(new QueryDeleteUserItem(item.getId()));
    }

    /** Takes a used plant product out of the room, shows the plant's new state and frees the tiles under it. */
    private void takeUsedItem(Room room, UserItem item, Pet pet) {
        this.announceTaken(room, item, false);
        room.sendComposer(new RoomUserStatusComposer(pet.getRoomUnit()).compose());
        room.sendComposer(new PetStatusUpdateComposer(pet).compose());
        this.releaseTiles(room, item);
    }

    /** The number after the second "_" of a furni name ("horse_dye_3" gives 3), or null when there is none. */
    private static Integer numberSuffix(String name) {
        String[] parts = name.split("_");
        if (parts.length < 3) return null;
        try {
            return Integer.parseInt(parts[2]);
        } catch (NumberFormatException _) {
            return null;
        }
    }

    private static void freeTiles(Room room, UserItem item) {
        room.updateTiles(room.getLayout()
                .getTilesAt(
                        room.getLayout().getTile(item.getX(), item.getY()),
                        item.getBaseItem().getWidth(),
                        item.getBaseItem().getLength(),
                        item.getRotation()));
    }
}
