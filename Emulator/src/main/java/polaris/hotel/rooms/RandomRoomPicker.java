package polaris.hotel.rooms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import polaris.hotel.users.User;

/** Picks the room for "Random room" and "Find new friends": one with people in it that the user can walk into. */
public final class RandomRoomPicker {
    private RandomRoomPicker() {}

    public static Optional<Room> pick(List<Room> rooms, List<RoomCategory> categories, User user) {
        Set<Integer> allowed = new HashSet<>();
        for (RoomCategory category : categories) allowed.add(category.getId());

        List<Room> choices = new ArrayList<>();
        for (Room room : rooms) {
            if ((room.isPublicRoom() || allowed.contains(room.getCategory())) && isWelcoming(room, user)) {
                choices.add(room);
            }
        }

        Collections.shuffle(choices);
        return choices.stream().findFirst();
    }

    /** Open, with somebody inside, a place left, and not the room the user is in or is banned from. */
    static boolean isWelcoming(Room room, User user) {
        int visitors = room.getUserCount();
        Room current = user.getUserInfo().getCurrentRoom();

        return room.getState() == RoomState.OPEN
                && visitors > 0
                && visitors < room.getUsersMax()
                && (current == null || current.getId() != room.getId())
                && !room.isBuildersClubTrialLocked()
                && !room.isBanned(user);
    }
}
