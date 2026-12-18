package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredWalkTargets;

/**
 * wf_act_pet_move (AIR action 77): the pets of the user selection (a name in the string param keeps only the pets of
 * that name, case-insensitive) walk to the nearest free tile of the first picked furni a path leads to. Legacy code
 * 163.
 */
public class WiredEffectPetMove extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 163;
    /** The editor's name field holds at most this many characters. */
    static final int MAX_NAME_LENGTH = 32;

    static final String INVALID_NAME = "wiredfurni.error.pet.name";

    public WiredEffectPetMove(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectPetMove(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(
                new int[0], new int[] {WiredSourceUtil.SOURCE_SELECTED}, new int[] {WiredSourceUtil.SOURCE_SELECTOR});
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        String name = settings.getStringParam() == null
                ? ""
                : settings.getStringParam().trim();
        if (name.length() > MAX_NAME_LENGTH) throw new WiredSaveRefusedException(INVALID_NAME);
        settings.setStringParam(name);
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.BOT_MOVE;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null || room.getLayout() == null) return;
        List<UserItem> targets = this.state().floorItems(ctx, 0);
        if (targets.isEmpty()) return;
        String name = this.state().text().trim();
        for (RoomUnit unit : this.state().users(ctx, 0)) {
            Pet pet = room.getPet(unit);
            if (pet == null || (!name.isEmpty() && !name.equalsIgnoreCase(pet.getName()))) continue;
            RoomTile tile = WiredWalkTargets.reachableTile(room, unit, targets);
            if (tile == null || tile.equals(unit.getCurrentLocation())) continue;
            pet.clearPosture();
            unit.setGoalLocation(tile);
            unit.setCanWalk(true);
        }
    }

    @Override
    protected long requiredCooldown() {
        return COOLDOWN_MOVEMENT;
    }
}
