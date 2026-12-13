package polaris.hotel.items.interactions.wired.selector;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWired;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredOfficialSelector;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

public class WiredEffectFurniNeighborhood extends InteractionWiredEffect implements WiredOfficialSelector {
    private static final Logger LOGGER = LoggerFactory.getLogger(WiredEffectFurniNeighborhood.class);

    public static final WiredEffectType type = WiredEffectType.FURNI_NEIGHBORHOOD_SELECTOR;

    private static final int SOURCE_USER_TRIGGER = 0;
    private static final int SOURCE_USER_SIGNAL = 1;
    private static final int SOURCE_USER_CLICKED = 2;
    private static final int SOURCE_FURNI_TRIGGER = 3;
    private static final int SOURCE_FURNI_PICKED = 4;
    private static final int SOURCE_FURNI_SIGNAL = 5;

    /**
     * The dialog and the saved row both carry the source as a bare int. Anything outside the six
     * sources falls back to the trigger user: stored as-is it would select nothing, silently.
     */
    private static int normalizeSourceType(int value) {
        return (value >= SOURCE_USER_TRIGGER && value <= SOURCE_FURNI_SIGNAL) ? value : SOURCE_USER_TRIGGER;
    }

    private static final int MAX_PICKED_FURNI = 20;
    private static final int MAX_TILE_OFFSETS = 441;
    private static final int GRID_RANGE = WiredNeighborhoodWire.RADIUS;

    private int sourceType = SOURCE_USER_TRIGGER;
    private boolean filterExisting = false;
    private boolean invert = false;
    private int targetOffsetX = 0;
    private int targetOffsetY = 0;
    private List<int[]> tileOffsets = new ArrayList<>();
    private List<Integer> pickedFurniIds = new ArrayList<>();

    public WiredEffectFurniNeighborhood(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectFurniNeighborhood(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null || tileOffsets.isEmpty()) return;

        boolean includeWiredItems = this.includeWiredTargets(ctx);

        List<int[]> sourcePositions = resolveSourcePositions(ctx, room);
        if (sourcePositions.isEmpty()) return;

        int totalRaw = 0;
        int wiredSkipped = 0;
        Set<UserItem> result = new LinkedHashSet<>();
        Set<UserItem> neighborhoodItems = new LinkedHashSet<>();
        for (int[] src : sourcePositions) {
            if (LOGGER.isDebugEnabled()) {
                LOGGER.debug("[FurniNeighborhood] Source: ({},{}), offsets: {}", src[0], src[1], tileOffsets.size());
            }
            for (int[] offset : getFullGridOffsets()) {
                int tx = src[0] + (offset[0] - this.targetOffsetX);
                int ty = src[1] + (offset[1] - this.targetOffsetY);

                for (UserItem item : room.getItemsAt(room.getLayout().getTile((short) tx, (short) ty))) {
                    if (item != null && (includeWiredItems || !(item instanceof InteractionWired))) {
                        neighborhoodItems.add(item);
                    }
                }
            }

            for (int[] offset : tileOffsets) {
                int tx = src[0] + (offset[0] - this.targetOffsetX);
                int ty = src[1] + (offset[1] - this.targetOffsetY);
                for (UserItem item : room.getItemsAt(room.getLayout().getTile((short) tx, (short) ty))) {
                    if (item == null) continue;
                    totalRaw++;
                    if (!includeWiredItems && item instanceof InteractionWired) {
                        wiredSkipped++;
                        if (LOGGER.isDebugEnabled()) {
                            LOGGER.debug(
                                    "[FurniNeighborhood]   SKIP wired item {} ({}) at ({},{})",
                                    item.getId(),
                                    item.getClass().getSimpleName(),
                                    tx,
                                    ty);
                        }
                    } else {
                        result.add(item);
                        if (LOGGER.isDebugEnabled()) {
                            LOGGER.debug(
                                    "[FurniNeighborhood]   KEEP item {} ({}) at ({},{})",
                                    item.getId(),
                                    item.getClass().getSimpleName(),
                                    tx,
                                    ty);
                        }
                    }
                }
            }
        }
        LOGGER.debug("[FurniNeighborhood] Raw={}, wiredSkipped={}, kept={}", totalRaw, wiredSkipped, result.size());

        result = this.applyNeighborhoodModifiers(
                result, neighborhoodItems, ctx.targets().items());

        // Always set the selector result — even if empty.
        // An empty result means no items matched the neighborhood, so downstream
        // effects should target nothing rather than falling back to the original targets.
        ctx.targets().setItems(result);
        LOGGER.debug("[FurniNeighborhood] Set {} items as targets", result.size());
    }

    private List<int[]> getFullGridOffsets() {
        List<int[]> offsets = new ArrayList<>();

        for (int y = -GRID_RANGE; y <= GRID_RANGE; y++) {
            for (int x = -GRID_RANGE; x <= GRID_RANGE; x++) {
                offsets.add(new int[] {x, y});
            }
        }

        return offsets;
    }

    private LinkedHashSet<UserItem> applyNeighborhoodModifiers(
            Set<UserItem> matchedTargets, Set<UserItem> neighborhoodTargets, Collection<UserItem> existingTargets) {
        LinkedHashSet<UserItem> matched = new LinkedHashSet<>(matchedTargets);

        LinkedHashSet<UserItem> picked = matched;
        if (this.invert) {
            picked = new LinkedHashSet<>(neighborhoodTargets);
            picked.removeAll(matched);
        }

        if (this.filterExisting) {
            picked.retainAll(this.toLinkedHashSet(existingTargets));
            return picked;
        }

        // Adds to what the stack's earlier selectors picked, like every other selector.
        LinkedHashSet<UserItem> result = this.toLinkedHashSet(existingTargets);
        result.addAll(picked);
        return result;
    }

    private List<int[]> resolveSourcePositions(WiredContext ctx, Room room) {
        switch (sourceType) {
            case SOURCE_USER_TRIGGER: {
                Optional<RoomUnit> actor = ctx.actor();
                if (actor.isPresent()) {
                    return Collections.singletonList(
                            new int[] {actor.get().getX(), actor.get().getY()});
                }

                return ctx.tile()
                        .map(tile -> Collections.singletonList(new int[] {tile.x, tile.y}))
                        .orElse(Collections.emptyList());
            }
            case SOURCE_USER_SIGNAL: {
                List<int[]> positions = ctx.targets().users().stream()
                        .map(user -> new int[] {user.getX(), user.getY()})
                        .collect(Collectors.toList());

                if (!positions.isEmpty()) {
                    return positions;
                }

                return ctx.actor()
                        .map(actor -> Collections.singletonList(new int[] {actor.getX(), actor.getY()}))
                        .orElse(Collections.emptyList());
            }
            case SOURCE_USER_CLICKED: {
                if (ctx.event().getTargetUnit().isPresent()) {
                    RoomUnit targetUnit = ctx.event().getTargetUnit().get();

                    return Collections.singletonList(new int[] {targetUnit.getX(), targetUnit.getY()});
                }

                List<int[]> positions = ctx.targets().users().stream()
                        .map(user -> new int[] {user.getX(), user.getY()})
                        .collect(Collectors.toList());

                if (!positions.isEmpty()) {
                    return positions;
                }

                // The triggering user, as when the stack's default selection held them.
                return ctx.actor()
                        .map(actor -> Collections.singletonList(new int[] {actor.getX(), actor.getY()}))
                        .orElse(Collections.emptyList());
            }
            case SOURCE_FURNI_TRIGGER: {
                return ctx.sourceItem()
                        .map(i -> Collections.singletonList(new int[] {i.getX(), i.getY()}))
                        .orElse(Collections.emptyList());
            }
            case SOURCE_FURNI_PICKED: {
                return pickedFurniIds.stream()
                        .map(room::getUserItem)
                        .filter(Objects::nonNull)
                        .map(i -> new int[] {i.getX(), i.getY()})
                        .collect(Collectors.toList());
            }
            case SOURCE_FURNI_SIGNAL: {
                List<int[]> positions = ctx.targets().items().stream()
                        .map(i -> new int[] {i.getX(), i.getY()})
                        .collect(Collectors.toList());

                if (!positions.isEmpty()) {
                    return positions;
                }

                return ctx.sourceItem()
                        .map(item -> Collections.singletonList(new int[] {item.getX(), item.getY()}))
                        .orElse(Collections.emptyList());
            }
            default:
                return Collections.emptyList();
        }
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        // Official layout: [isUser, rootX, rootY, ...drawing]; the source in the furni or user source
        // slot, filter and invert in the selector switches.
        int[] params = settings.getIntParams();
        if (params == null || params.length < 3) {
            throw new WiredSaveException("wf_slc_furni_neighborhood: intParams must hold the type and the root tile");
        }

        boolean user = params[0] == 1;
        int[] sources = user ? settings.getUserSourceTypes() : settings.getFurniSourceTypes();
        int official = (sources != null && sources.length > 0) ? sources[0] : WiredSourceUtil.SOURCE_TRIGGER;
        this.sourceType = normalizeSourceType(WiredNeighborhoodWire.privateSource(user, official));
        this.filterExisting = settings.isSelectorFilter();
        this.invert = settings.isSelectorInvert();
        this.targetOffsetX = WiredNeighborhoodWire.clampRoot(params[1]);
        this.targetOffsetY = WiredNeighborhoodWire.clampRoot(params[2]);
        this.tileOffsets = WiredNeighborhoodWire.decode(params, 3);
        if (this.tileOffsets.size() > MAX_TILE_OFFSETS) {
            this.tileOffsets = new ArrayList<>(this.tileOffsets.subList(0, MAX_TILE_OFFSETS));
        }

        this.pickedFurniIds = new ArrayList<>();
        if (this.sourceType == SOURCE_FURNI_PICKED && settings.getFurniIds() != null) {
            for (int id : settings.getFurniIds()) {
                if (pickedFurniIds.size() >= MAX_PICKED_FURNI) break;
                pickedFurniIds.add(id);
            }
        }

        this.setDelay(settings.getDelay());

        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug(
                    "[FurniNeighborhood] saveData: sourceType={}, filterExisting={}, invert={}, target=({},{}),"
                            + " offsets={}, pickedFurniIds={}",
                    sourceType,
                    filterExisting,
                    invert,
                    targetOffsetX,
                    targetOffsetY,
                    tileOffsets.size(),
                    pickedFurniIds);
            for (int[] o : tileOffsets) {
                LOGGER.debug("[FurniNeighborhood]   offset: ({}, {})", o[0], o[1]);
            }
            LOGGER.debug(
                    "[FurniNeighborhood]   raw intParams (len={}): {}",
                    params.length,
                    java.util.Arrays.toString(params));
        }

        return true;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        boolean pickMode = (sourceType == SOURCE_FURNI_PICKED);

        message.appendBoolean(pickMode);
        message.appendInt(pickMode ? MAX_PICKED_FURNI : 0);

        if (pickMode && !pickedFurniIds.isEmpty()) {
            message.appendInt(pickedFurniIds.size());
            pickedFurniIds.forEach(message::appendInt);
        } else {
            message.appendInt(0);
        }

        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");

        int[] drawing = WiredNeighborhoodWire.encode(this.tileOffsets);
        message.appendInt(3 + drawing.length);
        message.appendInt(WiredNeighborhoodWire.isUserSource(this.sourceType) ? 1 : 0);
        message.appendInt(this.targetOffsetX);
        message.appendInt(this.targetOffsetY);
        for (int bits : drawing) {
            message.appendInt(bits);
        }

        message.appendInt(0);
        message.appendInt(this.getType().code);
        message.appendInt(this.getDelay());
        message.appendInt(0);
    }

    @Override
    public int[] officialFurniSources() {
        return WiredNeighborhoodWire.isUserSource(this.sourceType)
                ? new int[] {WiredSourceUtil.SOURCE_TRIGGER}
                : new int[] {WiredNeighborhoodWire.officialSource(this.sourceType)};
    }

    @Override
    public int[] officialUserSources() {
        return WiredNeighborhoodWire.isUserSource(this.sourceType)
                ? new int[] {WiredNeighborhoodWire.officialSource(this.sourceType)}
                : new int[] {WiredSourceUtil.SOURCE_TRIGGER};
    }

    @Override
    public boolean selectorFilter() {
        return this.filterExisting;
    }

    @Override
    public boolean selectorInvert() {
        return this.invert;
    }

    @Override
    public WiredEffectType getType() {
        return type;
    }

    @Override
    public boolean isSelector() {
        return true;
    }

    @Override
    public boolean hasRequiredSelectorTargets(WiredContext ctx) {
        return ctx != null && ctx.targets().hasItems();
    }

    @Override
    public boolean usesExistingSelectorTargets() {
        return this.filterExisting;
    }

    @Override
    public String getWiredData() {
        return WiredManager.getGson()
                .toJson(new JsonData(
                        sourceType,
                        filterExisting,
                        invert,
                        targetOffsetX,
                        targetOffsetY,
                        tileOffsets,
                        pickedFurniIds,
                        getDelay()));
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.onPickUp();

        String wiredData = set.getString("wired_data");
        if (wiredData != null && wiredData.startsWith("{")) {
            JsonData data = WiredSelectorPayloadGuard.fromJson(wiredData, JsonData.class);
            if (data == null) return;

            this.sourceType = normalizeSourceType(data.sourceType);
            this.filterExisting = data.filterExisting;
            this.invert = data.invert;
            this.targetOffsetX = data.targetOffsetX;
            this.targetOffsetY = data.targetOffsetY;
            this.tileOffsets = data.tileOffsets != null ? data.tileOffsets : new ArrayList<>();
            this.pickedFurniIds = data.pickedFurniIds != null ? data.pickedFurniIds : new ArrayList<>();
            this.setDelay(data.delay);
        }
    }

    @Override
    public void onPickUp() {
        this.sourceType = SOURCE_USER_TRIGGER;
        this.filterExisting = false;
        this.invert = false;
        this.targetOffsetX = 0;
        this.targetOffsetY = 0;
        this.tileOffsets = new ArrayList<>();
        this.pickedFurniIds = new ArrayList<>();
        this.setDelay(0);
    }

    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    static class JsonData {
        int sourceType;
        boolean filterExisting;
        boolean invert;
        int targetOffsetX;
        int targetOffsetY;
        List<int[]> tileOffsets;
        List<Integer> pickedFurniIds;
        int delay;

        JsonData(
                int sourceType,
                boolean filterExisting,
                boolean invert,
                int targetOffsetX,
                int targetOffsetY,
                List<int[]> tileOffsets,
                List<Integer> pickedFurniIds,
                int delay) {
            this.sourceType = sourceType;
            this.filterExisting = filterExisting;
            this.invert = invert;
            this.targetOffsetX = targetOffsetX;
            this.targetOffsetY = targetOffsetY;
            this.tileOffsets = tileOffsets;
            this.pickedFurniIds = pickedFurniIds;
            this.delay = delay;
        }
    }
}
