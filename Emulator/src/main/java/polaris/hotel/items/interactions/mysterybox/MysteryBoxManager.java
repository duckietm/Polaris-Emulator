package polaris.hotel.items.interactions.mysterybox;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.items.RemoveFloorItemComposer;
import polaris.threading.ThreadPooling;
import polaris.threading.runnables.QueryDeleteUserItem;

/**
 * Mystery box: a box and a key of the same colour, held by two different players, opened together.
 *
 * <p>Clicking the box looks for a key of that colour somebody else placed in the room and opens a
 * wait both of them see; the key's owner may open it from the box as well. The other player's answer ends
 * it: each draws a prize from the catalog pool and both pieces of furniture are used up. Either player can walk away, and a
 * wait nobody answers expires on its own.
 *
 * <p>The open waits live in memory because they are worth nothing once the hotel restarts: the
 * furniture is still there and the two players can simply click again.
 */
public class MysteryBoxManager {
    static final int WAIT_SECONDS = 60;

    private static final MysteryBoxManager INSTANCE = new MysteryBoxManager();

    /** The open waits, by the id of the box they were opened on. */
    private final ConcurrentHashMap<Integer, MysteryBoxWait> waits = new ConcurrentHashMap<>();

    /** Who opened the wait on a box, by the box's id: the other player has to answer it. */
    private final ConcurrentHashMap<Integer, Integer> openers = new ConcurrentHashMap<>();

    private MysteryBoxManager() {}

    public static MysteryBoxManager getInstance() {
        return INSTANCE;
    }

    /** The wait open on this box, or null when there is none or the last one has expired. */
    public MysteryBoxWait waitOn(int boxItemId) {
        MysteryBoxWait wait = this.waits.get(boxItemId);

        if (wait == null) return null;

        if (Emulator.getIntUnixTimestamp() - wait.openedAt() > WAIT_SECONDS) {
            this.expire(wait);
            return null;
        }

        return wait;
    }

    /**
     * The box was clicked, by its owner or by somebody with a key of its colour in the room (AIR offers the action to
     * both). The first click opens the wait both players see; the other player's click on the box or the key ends it.
     */
    public void clickBox(User user, Room room, UserItem box) {
        if (user == null || room == null || box == null) return;

        int userId = user.getUserInfo().getId();
        boolean isOwner = box.getUserId() == userId;
        MysteryBoxWait open = this.waitOn(box.getId());

        if (open != null) {
            if (open.boxOwnerId() == userId || open.keyOwnerId() == userId) this.answer(user, room, open);
            return;
        }

        String colour = MysteryBoxColour.of(box.getBaseItem().getName());
        UserItem key = box.hasRentPeriod() ? null : this.findKey(room, colour, box.getUserId(), isOwner ? 0 : userId);

        if (key == null) {
            MysteryBoxSupport.tell(
                    user,
                    isOwner ? "furniture.mysterybox.no_key" : "furniture.mysterybox.no_own_key",
                    isOwner
                            ? "Nobody in this room has a key that fits this box."
                            : "Place your own key of this colour in the room first.");
            return;
        }

        User boxOwner = room.getUser(box.getUserId());
        User keyOwner = room.getUser(key.getUserId());

        if (boxOwner == null || boxOwner.getClient() == null || keyOwner == null || keyOwner.getClient() == null) {
            MysteryBoxSupport.tell(
                    user, "furniture.mysterybox.other_absent", "The other player has to be in this room as well.");
            return;
        }

        MysteryBoxWait wait = new MysteryBoxWait(
                box.getId(), box.getUserId(), key.getId(), key.getUserId(), Emulator.getIntUnixTimestamp());
        this.openers.put(box.getId(), userId);
        this.waits.put(box.getId(), wait);
        this.closeWhenUnanswered(wait);

        MysteryBoxSupport.sendWait(boxOwner);
        MysteryBoxSupport.sendWait(keyOwner);
    }

    /** Ends a wait nobody answered in time and closes the window both players still have open. */
    private void closeWhenUnanswered(MysteryBoxWait wait) {
        ThreadPooling threading = WiredPlatform.threading();

        if (threading == null) return;

        threading.run(() -> this.expire(wait), (WAIT_SECONDS + 1) * 1000L);
    }

    /** Takes the wait away; true only for the call that did. */
    private boolean close(MysteryBoxWait wait) {
        if (!this.waits.remove(wait.boxItemId(), wait)) return false;

        this.openers.remove(wait.boxItemId());
        return true;
    }

    void expire(MysteryBoxWait wait) {
        if (!this.close(wait)) return;

        GameEnvironment environment = WiredPlatform.gameEnvironment();

        if (environment == null) return;

        MysteryBoxSupport.sendClose(environment.getUserManager().getUser(wait.boxOwnerId()));
        MysteryBoxSupport.sendClose(environment.getUserManager().getUser(wait.keyOwnerId()));
    }

    /** A key of this colour somebody other than the box owner placed in this room; only {@code keyOwnerId}'s when set. */
    private UserItem findKey(Room room, String colour, int boxOwnerId, int keyOwnerId) {
        for (UserItem item : room.getFloorItems()) {
            if (item == null || item.getBaseItem() == null) continue;

            if (!(item instanceof InteractionMysteryBoxKey)) continue;

            if (item.getUserId() == boxOwnerId || item.hasRentPeriod()) continue;

            if (keyOwnerId > 0 && item.getUserId() != keyOwnerId) continue;

            if (!MysteryBoxColour.of(item.getBaseItem().getName()).equals(colour)) continue;

            return item;
        }

        return null;
    }

    /** The key was clicked. It only means something while its box is waiting for it. */
    public void clickKey(User user, Room room, UserItem key) {
        if (user == null || room == null || key == null) return;

        if (key.getUserId() != user.getUserInfo().getId()) return;

        MysteryBoxWait wait = this.waitFor(key.getId());

        if (wait == null) {
            MysteryBoxSupport.tell(
                    user, "furniture.mysterybox.no_box_waiting", "No mystery box is waiting for this key right now.");
            return;
        }

        this.answer(user, room, wait);
    }

    /**
     * The other player answered the wait: both draw a prize, box and key are used up and the wait is over. The player
     * who opened the wait cannot answer it. Nothing is used up unless there is a prize for both, and box and key leave the room before the
     * prizes are given, so neither can be picked up and used again. A rented box or key never opens a wait.
     */
    private void answer(User user, Room room, MysteryBoxWait wait) {
        Integer opener = this.openers.get(wait.boxItemId());

        if (opener != null && opener == user.getUserInfo().getId()) return;

        if (!this.close(wait)) return;

        UserItem box = room.getUserItem(wait.boxItemId());
        UserItem key = room.getUserItem(wait.keyItemId());
        User boxOwner = room.getUser(wait.boxOwnerId());
        User keyOwner = room.getUser(wait.keyOwnerId());

        if (box == null || key == null || boxOwner == null || keyOwner == null) {
            MysteryBoxSupport.sendClose(boxOwner);
            MysteryBoxSupport.sendClose(keyOwner);
            return;
        }

        MysteryBoxPrizes prizes = MysteryBoxPrizes.getInstance();
        String colour = MysteryBoxColour.of(box.getBaseItem().getName());
        CatalogItem boxPrize = prizes.drawCatalogItem(colour);
        CatalogItem keyPrize = prizes.drawCatalogItem(colour);

        if (boxPrize == null || keyPrize == null) {
            for (User player : List.of(boxOwner, keyOwner)) {
                MysteryBoxSupport.sendClose(player);
                MysteryBoxSupport.tell(
                        player, "furniture.mysterybox.no_prizes", "This box has no prizes yet. Nothing was used up.");
            }
            return;
        }

        if (!room.claimItem(box)) {
            MysteryBoxSupport.sendClose(keyOwner);
            MysteryBoxSupport.sendClose(boxOwner);
            return;
        }

        if (!room.claimItem(key)) {
            room.addUserItem(box);
            MysteryBoxSupport.sendClose(keyOwner);
            MysteryBoxSupport.sendClose(boxOwner);
            return;
        }

        MysteryBoxSupport.sendPrize(boxOwner, prizes.give(boxOwner, boxPrize));
        MysteryBoxSupport.sendPrize(keyOwner, prizes.give(keyOwner, keyPrize));

        this.consume(room, box);
        this.consume(room, key);
    }

    /** The wait a key is answering, if its box is still waiting for it. */
    MysteryBoxWait waitFor(int keyItemId) {
        for (MysteryBoxWait wait : this.waits.values()) {
            if (wait.keyItemId() != keyItemId) continue;

            return this.waitOn(wait.boxItemId());
        }

        return null;
    }

    /** Somebody walked away from the wait they are in; the other side is told it is over. */
    public void cancel(User user) {
        if (user == null) return;

        int userId = user.getUserInfo().getId();

        for (MysteryBoxWait wait : this.waits.values()) {
            if (wait.boxOwnerId() != userId && wait.keyOwnerId() != userId) continue;

            this.close(wait);

            Room room = user.getUserInfo().getCurrentRoom();
            User other = room == null
                    ? null
                    : room.getUser(wait.boxOwnerId() == userId ? wait.keyOwnerId() : wait.boxOwnerId());

            MysteryBoxSupport.sendClose(user);
            MysteryBoxSupport.sendClose(other);
            return;
        }
    }

    /** The box and the key are used up once they have been opened together. */
    private void consume(Room room, UserItem item) {
        room.removeUserItem(item);
        room.sendComposer(new RemoveFloorItemComposer(item).compose());
        Emulator.getThreading().runPersistence(new QueryDeleteUserItem(item.getId()));

        if (room.getLayout() != null) {
            room.updateTile(room.getLayout().getTile(item.getX(), item.getY()));
        }
    }
}
