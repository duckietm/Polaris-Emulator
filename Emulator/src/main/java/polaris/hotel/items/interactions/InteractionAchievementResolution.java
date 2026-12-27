package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import polaris.hotel.achievements.resolution.AchievementResolution;
import polaris.hotel.achievements.resolution.AchievementResolutionManager;
import polaris.hotel.achievements.resolution.ResolutionStatueData;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.ICycleable;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.wired.WiredEffectType;
import polaris.messages.ServerMessage;

/**
 * The resolution statue. The client decides from the furni's own data which window a click opens (picker or progress,
 * the engraving, the failed notice), so the statue carries its state, badge, owner and date; the promise itself is a row
 * of {@code achievement_resolutions}.
 */
public class InteractionAchievementResolution extends InteractionDefault implements ICycleable {
    public InteractionAchievementResolution(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionAchievementResolution(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    private static int now() {
        return (int) Instant.now().getEpochSecond();
    }

    private ResolutionStatueData data() {
        return ResolutionStatueData.parse(this.getExtradata());
    }

    /** Puts the promise on the statue ({@code null} for none) and shows it to the room, when anything changed. */
    public void show(Room room, AchievementResolution resolution, String ownerName, int now) {
        this.apply(room, ResolutionStatueData.of(resolution, ownerName, now));
    }

    private void apply(Room room, ResolutionStatueData data) {
        String extradata = data.serialize();
        if (extradata.equals(this.getExtradata())) return;

        this.setExtradata(extradata);
        this.needsUpdate(true);
        if (room != null) room.updateItem(this);
    }

    @Override
    public void serializeExtradata(ServerMessage serverMessage) {
        ResolutionStatueData data = this.data().at(now());

        serverMessage.appendInt(2 + (this.isLimited() ? 256 : 0));
        serverMessage.appendInt(4);
        serverMessage.appendString(String.valueOf(data.state()));
        serverMessage.appendString(data.badgeCode());
        serverMessage.appendString(data.ownerName());
        serverMessage.appendString(data.date());

        if (this.isLimited()) {
            serverMessage.appendInt(this.getLimitedSells());
            serverMessage.appendInt(this.getLimitedStack());
        }
    }

    /** The clock of a promise runs out while the room is open: the statue shows it without a click. */
    @Override
    public void cycle(Room room) {
        ResolutionStatueData data = this.data();
        ResolutionStatueData current = data.at(now());
        if (current != data) this.apply(room, current);
    }

    /** A click never steps through the states: those belong to the promise. */
    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        if (objects != null && objects.length >= 2 && objects[1] instanceof WiredEffectType) return;

        super.onClick(client, room, new Object[0]);
    }

    /** A failed statue taken back to the inventory is a new one. */
    @Override
    public void onPickUp(Room room) {
        super.onPickUp(room);

        if (this.data().at(now()).state() == ResolutionStatueData.FAILED) this.dropPromise();
    }

    /** The promise was the old owner's. An achieved statue keeps its engraving, as a trophy does. */
    @Override
    public void setUserId(int userId) {
        boolean leavesOwner = userId != this.getUserId();
        super.setUserId(userId);
        if (leavesOwner) this.dropPromise();
    }

    @Override
    public void needsDelete(boolean value) {
        super.needsDelete(value);
        if (value) AchievementResolutionManager.getInstance().clear(this.getId());
    }

    private void dropPromise() {
        if (this.data().state() != ResolutionStatueData.ACHIEVED) this.apply(null, ResolutionStatueData.NONE);
        AchievementResolutionManager.getInstance().clear(this.getId());
    }
}
