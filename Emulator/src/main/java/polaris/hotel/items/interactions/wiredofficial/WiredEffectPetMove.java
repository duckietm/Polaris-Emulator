package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.RideablePet;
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

    /** User source of this box alone: the pet with the name in the box. */
    static final int SOURCE_NAMED_PET = 102;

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
                new int[0], new int[] {WiredSourceUtil.SOURCE_SELECTED}, new int[] {SOURCE_NAMED_PET});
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
        for (RoomUnit unit : this.pets(ctx, room, name)) {
            Pet pet = room.getPet(unit);
            if (pet == null || (pet instanceof RideablePet horse && horse.getRider() != null)) continue;
            RoomTile tile = WiredWalkTargets.randomReachableTile(room, unit, targets);
            if (tile == null || tile.equals(unit.getCurrentLocation())) continue;
            pet.clearPosture();
            unit.getCacheable().put(Pet.SENT_BY_WIRED_KEY, true);
            unit.setCanWalk(true);
            unit.setGoalLocation(tile);
        }
    }

    /**
     * The units this run moves: the pets called {@code name} (source 102; none without a name), or those of the user
     * source. A name saved with another source, as boxes did before they had source 102, still narrows that source.
     */
    private List<RoomUnit> pets(WiredContext ctx, Room room, String name) {
        boolean byName = this.state().userSource(0) == SOURCE_NAMED_PET;
        if (byName && name.isEmpty()) return List.of();
        List<RoomUnit> units = new ArrayList<>();
        if (byName) {
            for (Pet pet : room.getCurrentPets().values()) if (pet.getRoomUnit() != null) units.add(pet.getRoomUnit());
        } else {
            units.addAll(this.state().users(ctx, 0));
        }
        if (!name.isEmpty()) {
            units.removeIf(unit -> {
                Pet pet = room.getPet(unit);
                return pet == null || !name.equalsIgnoreCase(pet.getName());
            });
        }
        return units;
    }

    @Override
    protected long requiredCooldown() {
        return COOLDOWN_MOVEMENT;
    }
}
