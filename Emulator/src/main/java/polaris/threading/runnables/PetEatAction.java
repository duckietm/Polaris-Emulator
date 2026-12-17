package polaris.threading.runnables;

import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.interactions.pets.InteractionPetFood;
import polaris.hotel.pets.GnomePet;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.pets.PetVocalsType;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;

public class PetEatAction implements Runnable {
    private final Pet pet;
    private final InteractionPetFood food;
    private final int bowlX;
    private final int bowlY;

    public PetEatAction(Pet pet, InteractionPetFood food) {
        this.pet = pet;
        this.food = food;
        this.bowlX = food == null ? -1 : food.getX();
        this.bowlY = food == null ? -1 : food.getY();
    }

    /**
     * The bowl may have been picked up or moved since the last bite; the pet then stops eating. The pet's own tile is
     * not checked: the bowl starts this as the pet steps onto it, before the step lands.
     */
    boolean stillAtTheBowl() {
        if (this.food == null) return false;

        return this.pet.getRoom().getUserItem(this.food.getId()) == this.food
                && this.food.getX() == this.bowlX
                && this.food.getY() == this.bowlY;
    }

    @Override
    public void run() {
        if (this.pet.getRoomUnit() != null && this.pet.getRoom() != null) {
            int currentState = this.food == null ? 0 : InteractionPetFood.portionState(this.food.getExtradata());

            // The last state is the empty bowl: it stays in the room and the pet stops there.
            if (this.pet.levelHunger >= 10
                    && this.stillAtTheBowl()
                    && InteractionPetFood.hasPortionLeft(
                            currentState, this.food.getBaseItem().getStateCount())) {
                // Say eating vocal on first bite
                if (currentState == 0 || Emulator.getRandom().nextInt(3) == 0) {
                    this.pet.say(this.pet.getPetData().randomVocal(PetVocalsType.EATING));
                }

                // Faster eating: reduce 40 hunger per bite instead of 20
                this.pet.addHunger(-40);
                polaris.hotel.quests.QuestProgressEvents.progress(
                        this.pet.getUserId(), polaris.hotel.quests.QuestGoalType.FEED_PET, 1);
                this.pet.setTask(PetTasks.EAT);
                this.pet.getRoomUnit().setCanWalk(false);

                // Advance food state (each bite uses up a portion)
                this.food.setExtradata((currentState + 1) + "");
                this.pet.getRoom().updateItem(this.food);

                if (this.pet instanceof GnomePet) {
                    if (this.pet.getPetData().getType() == 26) {
                        AchievementManager.progressAchievement(
                                Emulator.getGameEnvironment().getUserManager().getUser(this.pet.getUserId()),
                                Emulator.getGameEnvironment()
                                        .getAchievementManager()
                                        .getAchievement("GnomeFeeding"),
                                40);
                    } else {
                        AchievementManager.progressAchievement(
                                Emulator.getGameEnvironment().getUserManager().getUser(this.pet.getUserId()),
                                Emulator.getGameEnvironment()
                                        .getAchievementManager()
                                        .getAchievement("LeprechaunFeeding"),
                                40);
                    }
                } else {
                    AchievementManager.progressAchievement(
                            Emulator.getGameEnvironment().getUserManager().getUser(this.pet.getUserId()),
                            Emulator.getGameEnvironment()
                                    .getAchievementManager()
                                    .getAchievement("PetFeeding"),
                            40);
                }

                // Faster eating: 500ms between bites instead of 1000ms
                Emulator.getThreading().run(this, 500);
            } else {
                this.pet.setTask(PetTasks.FREE);
                this.pet.getRoomUnit().removeStatus(RoomUnitStatus.EAT);
                this.pet.getRoomUnit().setCanWalk(true);
                this.pet.getRoom().sendComposer(new RoomUserStatusComposer(this.pet.getRoomUnit()).compose());
            }
        }
    }
}
