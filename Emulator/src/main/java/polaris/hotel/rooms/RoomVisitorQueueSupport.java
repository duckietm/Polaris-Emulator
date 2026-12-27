package polaris.hotel.rooms;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.RoomQueueStatusMessage;

/**
 * AIR 13 room queue: the waiting line a user joins when a room is full,
 * instead of being bounced with {@code CantConnect(REASON_FULL)}.
 *
 * <p>The official client shows {@code room_queue} while it is in the queue and
 * drives it with {@code RoomQueueStatus} (our 2208) plus {@code ChangeQueue}
 * (3093), which moves between the visitor queue (target 2) and the spectator
 * queue (target 1). Inside a target the queue is split by type: {@code c} for
 * club members, {@code d} for everybody else, and the official
 * {@code RoomQueueWidgetHandler} prefers the club queue when the user has HC.
 *
 * <p>The queue is kept per room next to the room object, the same way the
 * handitem block and conf-invis room state are kept.
 */
public final class RoomVisitorQueueSupport {

    /** roomId -> (userId -> queue target), insertion ordered. */
    private static final Map<Integer, Map<Integer, Integer>> QUEUES = new ConcurrentHashMap<>();

    /** How long a freed place stays held for the waiter it was forwarded to (Habbo/Turbo: 30 s). */
    public static final long HELD_PLACE_MS = 30_000L;

    /** roomId -> (userId -> time in ms the held place runs out). */
    private static final Map<Integer, Map<Integer, Long>> HELD_PLACES = new ConcurrentHashMap<>();

    private RoomVisitorQueueSupport() {}

    /**
     * Puts the user at the end of the room's visitor queue and tells every
     * queued user its new position.
     *
     * @return the user's own position, 1 based.
     */
    public static int enqueue(Room room, User user) {
        return enqueue(room, user, RoomQueueStatusMessage.TARGET_VISITOR);
    }

    public static int enqueue(Room room, User user, int target) {
        if (room == null || user == null) {
            return 0;
        }

        Map<Integer, Integer> queue = QUEUES.computeIfAbsent(room.getId(), _ -> new LinkedHashMap<>());
        int userId = user.getUserInfo().getId();

        synchronized (queue) {
            queue.remove(userId);
            queue.put(userId, target);
        }

        user.getUserInfo().setRoomQueueId(room.getId());
        broadcastStatus(room);

        return positionOf(room, user);
    }

    /** Moves an already queued user between the visitor and spectator queue. */
    public static boolean changeQueue(Room room, User user, int target) {
        if (room == null || user == null) {
            return false;
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return false;
        }

        int userId = user.getUserInfo().getId();
        synchronized (queue) {
            if (!queue.containsKey(userId)) {
                return false;
            }
            queue.put(userId, target);
        }

        broadcastStatus(room);
        return true;
    }

    /** Removes the user from the queue of {@code room}, if it is in one. */
    public static boolean remove(Room room, User user) {
        if (room == null || user == null) {
            return false;
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return false;
        }

        boolean removed;
        synchronized (queue) {
            removed = queue.remove(user.getUserInfo().getId()) != null;
        }

        Map<Integer, Long> held = HELD_PLACES.get(room.getId());
        if (held != null) {
            held.remove(user.getUserInfo().getId());
        }

        if (removed) {
            broadcastStatus(room);
        }

        return removed;
    }

    /** Removes the user from every room queue; used on logout. */
    public static void removeEverywhere(User user) {
        if (user == null) {
            return;
        }

        int userId = user.getUserInfo().getId();
        for (Map.Entry<Integer, Map<Integer, Integer>> entry : QUEUES.entrySet()) {
            Map<Integer, Integer> queue = entry.getValue();
            synchronized (queue) {
                queue.remove(userId);
            }
        }
        for (Map<Integer, Long> held : HELD_PLACES.values()) {
            held.remove(userId);
        }
    }

    public static boolean isQueued(Room room, User user) {
        if (room == null || user == null) {
            return false;
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return false;
        }

        synchronized (queue) {
            return queue.containsKey(user.getUserInfo().getId());
        }
    }

    /** The users waiting for {@code room}, in queue order. */
    public static List<Integer> queuedUserIds(Room room) {
        if (room == null) {
            return new ArrayList<>();
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return new ArrayList<>();
        }

        synchronized (queue) {
            return new ArrayList<>(queue.keySet());
        }
    }

    /**
     * Pops the user at the front of the queue together with its queue target,
     * or null when the queue is empty. The target says whether it was waiting
     * in the spectator queue, which decides whether {@code YouAreNotSpectator}
     * has to be sent before forwarding it into the room.
     *
     * @return {@code {userId, target}} or null.
     */
    public static int[] pollNextQueued(Room room) {
        if (room == null) {
            return null;
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return null;
        }

        synchronized (queue) {
            Integer userId = nextInLine(queue, RoomVisitorQueueSupport::isClubMember);
            if (userId == null) {
                return null;
            }
            return new int[] {userId, queue.remove(userId)};
        }
    }

    /**
     * Whose turn it is: the front of the line, unless a visitor without HC stands there and a club member is waiting
     * for the visitor queue behind them, who goes first (the official club queue). A spectator at the front keeps
     * their turn.
     */
    static Integer nextInLine(Map<Integer, Integer> queue, IntPredicate clubMember) {
        Integer front = null;
        for (Map.Entry<Integer, Integer> entry : queue.entrySet()) {
            boolean visitor = entry.getValue() == RoomQueueStatusMessage.TARGET_VISITOR;
            if (front == null) {
                front = entry.getKey();
                if (!visitor) {
                    return front;
                }
            }
            if (visitor && clubMember.test(entry.getKey())) {
                return entry.getKey();
            }
        }

        return front;
    }

    /**
     * How many visitors wait ahead of {@code userId} in each queue type, as the official client reads it: a club
     * member reads {@code c} (the club members ahead), everybody else {@code d} (all club members plus the others
     * ahead). With both types present the client shows the HC text to club members.
     */
    static Map<String, Integer> visitorQueueSizes(Map<Integer, Integer> queue, int userId, IntPredicate clubMember) {
        boolean club = clubMember.test(userId);
        boolean passed = false;
        int clubAhead = 0;
        int normalAhead = 0;

        for (Map.Entry<Integer, Integer> entry : queue.entrySet()) {
            if (entry.getKey() == userId) {
                passed = true;
                continue;
            }
            if (entry.getValue() != RoomQueueStatusMessage.TARGET_VISITOR) {
                continue;
            }
            if (clubMember.test(entry.getKey())) {
                if (!club || !passed) {
                    clubAhead++;
                }
            } else if (!passed) {
                normalAhead++;
            }
        }

        Map<String, Integer> sizes = new LinkedHashMap<>();
        sizes.put(RoomQueueStatusMessage.QUEUE_TYPE_CLUB, clubAhead);
        sizes.put(RoomQueueStatusMessage.QUEUE_TYPE_NORMAL, clubAhead + normalAhead);
        return sizes;
    }

    private static boolean isClubMember(int userId) {
        User user = onlineUser(userId);
        return user != null && RoomQueueStatusMessage.QUEUE_TYPE_CLUB.equals(queueTypeOf(user));
    }

    private static User onlineUser(int userId) {
        GameEnvironment environment = polaris.Emulator.getGameEnvironment();
        return environment == null ? null : environment.getUserManager().getUser(userId);
    }

    /** Pops the user at the front of the queue, or null when it is empty. */
    public static Integer pollNext(Room room) {
        if (room == null) {
            return null;
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return null;
        }

        synchronized (queue) {
            for (Integer userId : queue.keySet()) {
                queue.remove(userId);
                return userId;
            }
        }

        return null;
    }

    public static void clear(Room room) {
        if (room != null) {
            QUEUES.remove(room.getId());
            HELD_PLACES.remove(room.getId());
        }
    }

    /**
     * Keeps a freed place of {@code room} for the waiter forwarded to it, so nobody walking in meanwhile takes it
     * and sends them to the back of the line.
     */
    public static void holdPlace(Room room, int userId, long nowMs) {
        if (room == null || userId <= 0) {
            return;
        }

        HELD_PLACES
                .computeIfAbsent(room.getId(), _ -> new ConcurrentHashMap<>())
                .put(userId, nowMs + HELD_PLACE_MS);
    }

    /** Whether {@code userId} has a place of {@code room} held that has not run out. */
    public static boolean hasHeldPlace(Room room, int userId, long nowMs) {
        if (room == null) {
            return false;
        }

        Map<Integer, Long> held = HELD_PLACES.get(room.getId());
        if (held == null) {
            return false;
        }

        Long until = held.get(userId);
        return until != null && until > nowMs;
    }

    /** The places of {@code room} still held for forwarded waiters; run-out ones are dropped. */
    public static int heldPlaces(Room room, long nowMs) {
        if (room == null) {
            return 0;
        }

        Map<Integer, Long> held = HELD_PLACES.get(room.getId());
        if (held == null) {
            return 0;
        }

        held.values().removeIf(until -> until <= nowMs);
        return held.size();
    }

    /**
     * The user is now in {@code enteredRoomId} (0: none): they leave every line and give back every held place,
     * so no later turn forwards them out of where they are. Returns the rooms whose line or held places changed.
     */
    public static List<Integer> leaveAll(User user, int enteredRoomId) {
        List<Integer> changed = new ArrayList<>();
        if (user == null) {
            return changed;
        }

        int userId = user.getUserInfo().getId();
        for (Map.Entry<Integer, Map<Integer, Integer>> entry : QUEUES.entrySet()) {
            Map<Integer, Integer> queue = entry.getValue();
            boolean removed;
            synchronized (queue) {
                removed = queue.remove(userId) != null;
            }
            if (removed) {
                changed.add(entry.getKey());
            }
        }

        for (Map.Entry<Integer, Map<Integer, Long>> entry : HELD_PLACES.entrySet()) {
            if (entry.getValue().remove(userId) != null
                    && entry.getKey() != enteredRoomId
                    && !changed.contains(entry.getKey())) {
                changed.add(entry.getKey());
            }
        }

        return changed;
    }

    /** Sends the current position to every user waiting for {@code room}. */
    public static void broadcastStatus(Room room) {
        if (room == null) {
            return;
        }

        Map<Integer, Integer> queue = QUEUES.get(room.getId());
        if (queue == null) {
            return;
        }

        List<Integer> order;
        Map<Integer, Integer> targets;
        synchronized (queue) {
            order = new ArrayList<>(queue.keySet());
            targets = new LinkedHashMap<>(queue);
        }

        Map<Integer, Integer> present = new LinkedHashMap<>(targets);
        present.keySet().removeIf(userId -> onlineUser(userId) == null);

        for (Integer userId : order) {
            User queued = onlineUser(userId);
            if (queued == null || queued.getClient() == null) {
                continue;
            }

            int target = targets.getOrDefault(userId, RoomQueueStatusMessage.TARGET_VISITOR);
            if (target == RoomQueueStatusMessage.TARGET_VISITOR) {
                queued.getClient()
                        .sendResponse(new RoomQueueStatusMessage(
                                room.getId(),
                                "visitors",
                                target,
                                visitorQueueSizes(present, userId, RoomVisitorQueueSupport::isClubMember)));
                continue;
            }

            String queueType = queueTypeOf(queued);
            int ahead = 0;

            for (Integer otherId : order) {
                if (otherId.equals(userId)) {
                    break;
                }
                User other = onlineUser(otherId);
                if (other == null) {
                    continue;
                }
                if (targets.getOrDefault(otherId, RoomQueueStatusMessage.TARGET_VISITOR) != target) {
                    continue;
                }
                if (!queueTypeOf(other).equals(queueType)) {
                    continue;
                }
                ahead++;
            }

            queued.getClient().sendResponse(RoomQueueStatusMessage.forPosition(room.getId(), target, queueType, ahead));
        }
    }

    private static int positionOf(Room room, User user) {
        List<Integer> order = queuedUserIds(room);
        int index = order.indexOf(user.getUserInfo().getId());

        return index < 0 ? 0 : index + 1;
    }

    private static String queueTypeOf(User user) {
        return user.getUserStats() != null && user.getUserStats().hasActiveClub()
                ? RoomQueueStatusMessage.QUEUE_TYPE_CLUB
                : RoomQueueStatusMessage.QUEUE_TYPE_NORMAL;
    }
}
