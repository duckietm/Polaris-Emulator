package polaris.messages.incoming.rooms.pets;

import polaris.hotel.pets.MonsterplantPet;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.breeding.MonsterplantBreedingRequests;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.pets.breeding.PetBreedingStartComposer;

/**
 * Breeding two monsterplants. When both belong to the same player there is nobody to ask and it
 * happens at once; when they belong to two, the owner of the second plant is asked and the plants
 * are only spent once they have said yes.
 */
public class BreedMonsterplantsEvent extends MessageHandler {
    /** The states of the official {@code BreedPets} composer. */
    private static final int STATE_START = 0;

    private static final int STATE_CANCEL = 1;
    private static final int STATE_ACCEPT = 2;

    /**
     * The states the client reads back (official RoomWidgetPetBreedingEvent): 3 is TYPE_REQUEST,
     * "somebody is asking you"; 0 would open the window without the accept button.
     */
    private static final int ANSWER_ASKED = 3;

    private static final int ANSWER_CANCELLED = 1;
    private static final int ANSWER_ACCEPTED = 2;

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int state = this.packet.readInt();
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();

        if (room == null) return;

        Pet petOne = room.getPet(this.packet.readInt());
        Pet petTwo = room.getPet(this.packet.readInt());

        if (!(petOne instanceof MonsterplantPet plantOne) || !(petTwo instanceof MonsterplantPet plantTwo)) return;

        if (plantOne == plantTwo || !plantOne.breedable() || !plantTwo.breedable()) return;

        int senderId = this.client.getUser().getUserInfo().getId();

        // One of the two plants has to be the sender's, and the other has to be theirs as well or
        // open to everybody.
        boolean ownsOne = plantOne.getUserId() == senderId;
        boolean ownsTwo = plantTwo.getUserId() == senderId;

        if (!ownsOne && !ownsTwo) return;

        // The answer to a request needs no public plant: the asker's plant is usually private, and the asker opened
        // the request with it. Refusing that answer left the asker waiting for a reply that never came.
        boolean answersRequest = state != STATE_START && requestStandsBetween(plantOne, plantTwo);

        if (!answersRequest && !ownsOne && !plantOne.isPubliclyBreedable()) return;

        if (!answersRequest && !ownsTwo && !plantTwo.isPubliclyBreedable()) return;

        // The sender always speaks about their own plant first.
        MonsterplantPet mine = ownsOne ? plantOne : plantTwo;
        MonsterplantPet theirs = ownsOne ? plantTwo : plantOne;

        switch (state) {
            case STATE_START -> this.start(room, mine, theirs);
            case STATE_CANCEL -> this.cancel(room, mine, theirs);
            case STATE_ACCEPT -> this.accept(room, mine, theirs);
            default -> {}
        }
    }

    private void start(Room room, MonsterplantPet mine, MonsterplantPet theirs) {
        if (theirs.getUserId() == mine.getUserId()) {
            // Both plants are the sender's: there is nobody to ask.
            mine.breed(theirs);
            return;
        }

        User other = room.getUser(theirs.getUserId());

        if (other == null || other.getClient() == null) {
            // The owner of the other plant has left: the asker hears so instead of waiting.
            this.client.sendResponse(new PetBreedingStartComposer(ANSWER_CANCELLED, 0, 0));
            return;
        }

        MonsterplantBreedingRequests.getInstance().open(mine.getUserId(), mine.getId(), theirs.getId());

        other.getClient().sendResponse(new PetBreedingStartComposer(ANSWER_ASKED, theirs.getId(), mine.getId()));
    }

    /** Whether one of the two plants asked the other and the request is still open. */
    static boolean requestStandsBetween(MonsterplantPet one, MonsterplantPet two) {
        MonsterplantBreedingRequests requests = MonsterplantBreedingRequests.getInstance();
        MonsterplantBreedingRequests.Request onOne = requests.on(one.getId());
        MonsterplantBreedingRequests.Request onTwo = requests.on(two.getId());

        return (onOne != null && onOne.requesterPetId() == two.getId())
                || (onTwo != null && onTwo.requesterPetId() == one.getId());
    }

    /**
     * Either side can walk away: the one who asked withdraws the request standing on the other
     * plant, the one who was asked refuses the request standing on their own.
     */
    private void cancel(Room room, MonsterplantPet mine, MonsterplantPet theirs) {
        MonsterplantBreedingRequests requests = MonsterplantBreedingRequests.getInstance();
        int key = requests.on(mine.getId()) != null ? mine.getId() : theirs.getId();
        MonsterplantBreedingRequests.Request request = requests.close(key);

        if (request == null) return;

        this.tell(room, request.requesterId(), new PetBreedingStartComposer(ANSWER_CANCELLED, 0, 0));
        this.tell(room, theirs.getUserId(), new PetBreedingStartComposer(ANSWER_CANCELLED, 0, 0));
        this.client.sendResponse(new PetBreedingStartComposer(ANSWER_CANCELLED, 0, 0));
    }

    private void accept(Room room, MonsterplantPet mine, MonsterplantPet theirs) {
        MonsterplantBreedingRequests.Request request =
                MonsterplantBreedingRequests.getInstance().on(mine.getId());

        // Only the plant that was asked for can accept, and only for the plant that asked.
        if (request == null || request.requesterPetId() != theirs.getId()) return;

        MonsterplantBreedingRequests.getInstance().close(mine.getId());

        this.tell(room, request.requesterId(), new PetBreedingStartComposer(ANSWER_ACCEPTED, 0, 0));
        this.client.sendResponse(new PetBreedingStartComposer(ANSWER_ACCEPTED, 0, 0));

        theirs.breed(mine);
    }

    private void tell(Room room, int userId, PetBreedingStartComposer composer) {
        User user = room.getUser(userId);

        if (user != null && user.getClient() != null) user.getClient().sendResponse(composer);
    }
}
