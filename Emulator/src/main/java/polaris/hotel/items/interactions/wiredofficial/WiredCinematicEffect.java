package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredCinematicTarget;

/**
 * The cinematic camera actions (AIR 70-80, 86). Every one has the viewers (the players whose camera it drives) as its
 * first user selection; a save is normalized to the ranges AIR's editors allow ({@link #normalize}), as the official
 * editors do no checks of their own. Furni selections read source 100 as the first picks and 101 as the second.
 */
abstract class WiredCinematicEffect extends WiredOfficialEffect {
    /** The user selection of the viewers. */
    static final int VIEWERS = 0;

    WiredCinematicEffect(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    WiredCinematicEffect(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The box's default int params. */
    abstract int[] defaultInts();

    /** The default furni source of each furni selection (none for most). */
    int[] defaultFurniSources() {
        return new int[0];
    }

    /** The default user source of each user selection: the viewers, then the box's others. */
    int[] defaultUserSources() {
        return new int[] {WiredSourceUtil.SOURCE_TRIGGER};
    }

    /**
     * The int params as the box keeps them: {@code ints} (already sized to the defaults) cut into AIR's ranges. Throws
     * {@link polaris.hotel.items.interactions.wired.WiredSaveRefusedException} for a save that cannot work.
     */
    abstract int[] normalize(int[] ints, WiredSettings settings, Room room);

    @Override
    final WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(this.defaultInts(), this.defaultFurniSources(), this.defaultUserSources());
    }

    @Override
    final void validate(WiredSettings settings, Room room) {
        int[] sized = WiredOfficialBoxState.sized(settings.getIntParams(), this.defaultInts());
        settings.setIntParams(this.normalize(sized, settings, room));
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.SHOW_MESSAGE;
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.state().userSource(VIEWERS) == WiredSourceUtil.SOURCE_TRIGGER;
    }

    /** The players of the viewers selection this run (pets and bots have no camera). */
    final List<User> viewers(WiredContext ctx, Room room) {
        List<User> users = new ArrayList<>();
        for (RoomUnit unit : this.state().users(ctx, VIEWERS)) {
            if (unit.getRoomUnitType() != RoomUnitType.USER) continue;
            User user = room.getUser(unit);
            if (user != null && user.getUserInfo() != null && !users.contains(user)) users.add(user);
        }
        return users;
    }

    /** The viewers whose camera WIRED controls; one without the control is reported ({@link WiredCinematic}). */
    final List<User> controlledViewers(WiredContext ctx, Room room) {
        List<User> controlled = this.viewers(ctx, room);
        controlled.removeIf(viewer -> !WiredCinematic.requireControl(room, viewer));
        return controlled;
    }

    /** The furni of a selection this run: source 100 the first picks, 101 the second, any other its own furni. */
    final List<UserItem> items(WiredContext ctx, int slot) {
        Room room = ctx.room();
        WiredOfficialBoxState state = this.state();
        int source = state.furniSource(slot);
        List<UserItem> picks = state.pickedItems(room, source == WiredOfficialBoxState.SOURCE_SECOND_PICKS ? 1 : 0);
        if (source == WiredOfficialBoxState.SOURCE_SECOND_PICKS) source = WiredSourceUtil.SOURCE_SELECTED;
        List<UserItem> items = new ArrayList<>();
        for (UserItem item : WiredSourceUtil.resolveItems(ctx, source, picks)) {
            if (item != null && room != null && room.getUserItem(item.getId()) != null && !items.contains(item)) {
                items.add(item);
            }
        }
        return items;
    }

    /** The picks a furni selection's source reads ({@link #items}), for a variable reference. */
    final List<UserItem> sourcePicks(Room room, int slot) {
        int source = this.state().furniSource(slot);
        return this.state().pickedItems(room, source == WiredOfficialBoxState.SOURCE_SECOND_PICKS ? 1 : 0);
    }

    /** The furni source a variable reference of the selection reads with ({@link #sourcePicks}). */
    final int variableFurniSource(int slot) {
        int source = this.state().furniSource(slot);
        return source == WiredOfficialBoxState.SOURCE_SECOND_PICKS ? WiredSourceUtil.SOURCE_SELECTED : source;
    }

    /** The objects of a merged furni-or-users selection: the users of {@code userSlot}, or the furni of the other. */
    final List<WiredCinematicTarget> targets(WiredContext ctx, boolean users, int furniSlot, int userSlot) {
        List<WiredCinematicTarget> targets = new ArrayList<>();
        if (users) {
            for (RoomUnit unit : this.state().users(ctx, userSlot)) targets.add(WiredCinematicTarget.of(unit));
        } else {
            for (UserItem item : this.items(ctx, furniSlot)) targets.add(WiredCinematicTarget.of(item));
        }
        return targets;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static int bool(int value) {
        return value != 0 ? 1 : 0;
    }
}
