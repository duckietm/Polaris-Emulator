package polaris.hotel.wired.core;

import java.time.ZonedDateTime;
import java.time.temporal.WeekFields;
import java.util.Locale;
import polaris.hotel.bots.Bot;
import polaris.hotel.games.Game;
import polaris.hotel.games.GamePlayer;
import polaris.hotel.games.GameTeam;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.FurnitureDirections;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.WiredChestLid;
import polaris.hotel.items.interactions.InteractionWired;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.BuildersClubPalette;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomRightLevels;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.DanceType;
import polaris.hotel.users.User;
import polaris.hotel.users.UserGender;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.arrays.WiredArrayRuntimeSupport;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredUserEffects;
import polaris.messages.outgoing.users.UserProfileLevel;
import polaris.util.HotelDateTimeUtil;

public final class WiredInternalVariableSupport {
    private static final ThreadLocal<Boolean> USER_MOVE_INSTANT_OVERRIDE = new ThreadLocal<>();
    private static final ThreadLocal<FurniMoveOrigin> FURNI_MOVE_ORIGIN = new ThreadLocal<>();

    /** The box and stack a furni placement write comes from, so it moves like any wired move. */
    private record FurniMoveOrigin(UserItem stackItem, WiredContext ctx) {}

    private static final ThreadLocal<UserMoveBatch> USER_MOVE_BATCH = new ThreadLocal<>();
    private static final ThreadLocal<Integer> USER_MOVE_BATCH_DEPTH = new ThreadLocal<>();

    private WiredInternalVariableSupport() {}

    public static String normalizeKey(String key) {
        return WiredInternalVariableRegistry.DEFAULT.normalize(key);
    }

    public static boolean canUseUserDestination(String key) {
        return WiredInternalVariableRegistry.DEFAULT.supports(
                key, WiredInternalVariableRegistry.Capability.USER_DESTINATION);
    }

    public static boolean canUseFurniDestination(String key) {
        return WiredInternalVariableRegistry.DEFAULT.supports(
                key, WiredInternalVariableRegistry.Capability.FURNI_DESTINATION);
    }

    public static boolean canUseUserReference(String key) {
        return WiredInternalVariableRegistry.DEFAULT.supports(
                key, WiredInternalVariableRegistry.Capability.USER_REFERENCE);
    }

    public static boolean canUseFurniReference(String key) {
        return WiredInternalVariableRegistry.DEFAULT.supports(
                key, WiredInternalVariableRegistry.Capability.FURNI_REFERENCE);
    }

    public static boolean canUseRoomReference(String key) {
        return WiredInternalVariableRegistry.DEFAULT.supports(
                key, WiredInternalVariableRegistry.Capability.ROOM_REFERENCE);
    }

    public static boolean canUseRoomDestination(String key) {
        return WiredInternalVariableRegistry.DEFAULT.supports(
                key, WiredInternalVariableRegistry.Capability.ROOM_DESTINATION);
    }

    public static boolean canUseContextReference(String key) {
        String normalized = normalizeKey(key);
        return WiredArrayRuntimeSupport.isValidCaptureProjectionPath(normalized)
                || WiredInternalVariableRegistry.DEFAULT.supports(
                        normalized, WiredInternalVariableRegistry.Capability.CONTEXT_REFERENCE);
    }

    public static boolean hasUserValue(Room room, RoomUnit roomUnit, String key) {
        if (room == null || roomUnit == null) {
            return false;
        }

        User user = room.getUser(roomUnit);
        Bot bot = room.getBot(roomUnit);
        Pet pet = room.getPet(roomUnit);
        String normalized = normalizeKey(key);

        return switch (normalized) {
            case "@index",
                    "@type",
                    "@level",
                    "@achievement_score",
                    "@position_x",
                    "@position_y",
                    "@position",
                    "@direction",
                    "@altitude" -> true;
            case "@gender" -> user != null || bot != null;
            case "@is_hc" -> user != null && user.getUserStats().hasActiveClub();
            case "@has_rights" ->
                user != null
                        && (room.hasRights(user)
                                || room.getGuildRightLevel(user).isEqualOrGreaterThan(RoomRightLevels.GUILD_RIGHTS));
            case "@is_group_admin" ->
                user != null && room.getGuildRightLevel(user).isEqualOrGreaterThan(RoomRightLevels.GUILD_ADMIN);
            case "@is_owner" -> user != null && room.isOwner(user);
            case "@is_muted" -> (user != null && room.isMuted(user)) || (pet != null && pet.isMuted());
            case "@is_trading" -> user != null && room.getActiveTradeForUser(user) != null;
            case "@is_frozen" -> WiredFreezeUtil.isFrozen(roomUnit);
            case "@effect_id" -> roomUnit.getEffectId() > 0;
            case "@wired_effect" -> user != null || bot != null;
            case "@is_camera_controlled" -> user != null && WiredCinematic.isControlled(room, user);
            case "@player_score" ->
                user != null && user.getUserInfo() != null && user.getUserInfo().getGamePlayer() != null;
            case "@team_score", "@team_color", "@team_type" -> getTeamEffectData(roomUnit.getEffectId()) != null;
            case "@sign" -> roomUnit.hasStatus(RoomUnitStatus.SIGN);
            case "@dance" -> roomUnit.getDanceType() != null && roomUnit.getDanceType() != DanceType.NONE;
            case "@is_idle" -> roomUnit.isIdle();
            case "@handitem_id" -> roomUnit.getHandItem() > 0;
            case "@favourite_group_id" -> user != null && user.getUserStats().guild > 0;
            case "@room_entry.method" -> user != null && hasRoomEntryMethod(user);
            case "@room_entry.teleport_id" -> user != null && user.getUserInfo().getRoomEntryTeleportId() > 0;
            case "@user_id" -> user != null;
            case "@bot_id" -> bot != null;
            case "@pet_id" -> pet != null;
            case "@pet_owner_id" -> pet != null && pet.getUserId() > 0;
            case WiredHabbiconVariables.HABBICON -> WiredHabbiconVariables.has(room, roomUnit);
            case String transaction
            when WiredTransactionVariables.isUserKey(transaction) ->
                WiredTransactionVariables.has(room, user, transaction);
            case String smart when WiredSmartVariables.isUserKey(smart) -> WiredSmartVariables.hasUserValue(pet, smart);
            default -> false;
        };
    }

    /** As {@link #hasFurniValue(UserItem, String)}, and also the projectile variables the room tracks. */
    public static boolean hasFurniValue(Room room, UserItem item, String key) {
        String normalized = normalizeKey(key);

        if (WiredProjectileFlight.isProjectileKey(normalized)) {
            return room != null
                    && room.getWiredRuntime() != null
                    && room.getWiredRuntime().getProjectileFlights().holds(item, normalized);
        }

        if ("@can_move_freely".equals(normalized)) {
            return room != null
                    && room.getWiredRuntime() != null
                    && room.getWiredRuntime().movesFreely(item);
        }

        return hasFurniValue(item, normalized);
    }

    public static boolean hasFurniValue(UserItem item, String key) {
        if (item == null || item.getBaseItem() == null) {
            return false;
        }

        String normalized = normalizeKey(key);

        return switch (normalized) {
            case "@id",
                    "@class_id",
                    "@height",
                    "@state",
                    "@position_x",
                    "@position_y",
                    "@position",
                    "@occupation",
                    "@rotation",
                    "@altitude",
                    "@is_invisible",
                    "@type",
                    "@owner_id",
                    "@dimensions.x",
                    "@dimensions.y" -> true;
            case "~teleport.target_id" -> item.getTeleportTargetId() > 0;
            case BuildersClubPalette.RGB,
                    BuildersClubPalette.RED,
                    BuildersClubPalette.GREEN,
                    BuildersClubPalette.BLUE -> BuildersClubPalette.hasColor(item);
            case String smart
            when WiredSmartVariables.isFurniKey(smart) -> WiredSmartVariables.hasFurniValue(item, smart);
            case "@wallitem_offset" -> item.getBaseItem().getType() == FurnitureType.WALL;
            case "@gravity" -> item.getBaseItem().getType() == FurnitureType.FLOOR;
            case "@opacity" -> true;
            case "@is_stackable" -> item.getBaseItem().allowStack();
            case "@can_stand_on" -> item.getBaseItem().allowWalk();
            case "@can_sit_on" -> item.getBaseItem().allowSit();
            case "@can_lay_on" -> item.getBaseItem().allowLay();
            default -> false;
        };
    }

    public static boolean hasRoomValue(Room room, String key) {
        return room != null && canUseRoomReference(key);
    }

    public static Integer readUserValue(Room room, RoomUnit roomUnit, String key) {
        if (room == null || roomUnit == null) {
            return null;
        }

        User user = room.getUser(roomUnit);
        Bot bot = room.getBot(roomUnit);
        Pet pet = room.getPet(roomUnit);
        String normalized = normalizeKey(key);

        return switch (normalized) {
            case "@index" -> roomUnit.getId();
            case "@type" -> getUserTypeValue(user, bot, pet);
            case "@gender" -> getGenderValue(user, bot);
            // The account level the extended profile shows, from the achievement score; not the room rights.
            case "@level" ->
                (user != null)
                        ? UserProfileLevel.accountLevel(user.getUserStats().getAchievementScore())
                        : 0;
            case "@achievement_score" -> (user != null) ? user.getUserStats().getAchievementScore() : null;
            case "@is_hc" -> (user != null && user.getUserStats().hasActiveClub()) ? 1 : 0;
            case "@has_rights" ->
                (user != null
                                && (room.hasRights(user)
                                        || room.getGuildRightLevel(user)
                                                .isEqualOrGreaterThan(RoomRightLevels.GUILD_RIGHTS)))
                        ? 1
                        : 0;
            case "@is_group_admin" ->
                (user != null && room.getGuildRightLevel(user).isEqualOrGreaterThan(RoomRightLevels.GUILD_ADMIN))
                        ? 1
                        : 0;
            case "@is_owner" -> (user != null && room.isOwner(user)) ? 1 : 0;
            case "@is_muted" -> ((user != null && room.isMuted(user)) || (pet != null && pet.isMuted())) ? 1 : 0;
            case "@is_trading" -> (user != null && room.getActiveTradeForUser(user) != null) ? 1 : 0;
            case "@is_frozen" -> WiredFreezeUtil.isFrozen(roomUnit) ? 1 : 0;
            case "@effect_id" -> roomUnit.getEffectId();
            case "@wired_effect" -> user != null || bot != null ? WiredUserEffects.worn(roomUnit) : null;
            case "@is_camera_controlled" -> user != null && WiredCinematic.isControlled(room, user) ? 1 : 0;
            case "@team_score" -> getUserTeamScore(room, user);
            case "@player_score" ->
                user == null || user.getUserInfo() == null || user.getUserInfo().getGamePlayer() == null
                        ? null
                        : user.getUserInfo().getGamePlayer().getScore();
            case "@team_color" -> getTeamColorId(roomUnit.getEffectId());
            case "@team_type" -> getTeamTypeId(roomUnit.getEffectId());
            case "@sign" -> parseStatusInteger(roomUnit, RoomUnitStatus.SIGN);
            case "@dance" ->
                (roomUnit.getDanceType() != null) ? roomUnit.getDanceType().getType() : 0;
            case "@is_idle" -> roomUnit.isIdle() ? 1 : 0;
            case "@handitem_id" -> roomUnit.getHandItem();
            case "@position_x" -> (int) roomUnit.getX();
            case "@position_y" -> (int) roomUnit.getY();
            case "@position" -> packPosition(roomUnit.getX(), roomUnit.getY());
            case "@direction" ->
                (roomUnit.getBodyRotation() != null)
                        ? (int) roomUnit.getBodyRotation().getValue()
                        : 0;
            case "@altitude" -> (int) Math.round(roomUnit.getZ() * 100);
            case "@favourite_group_id" -> (user != null) ? user.getUserStats().guild : null;
            case "@room_entry.method" -> getRoomEntryMethodValue(user);
            case "@room_entry.teleport_id" ->
                (user != null) ? user.getUserInfo().getRoomEntryTeleportId() : null;
            case "@user_id" -> (user != null) ? user.getUserInfo().getId() : null;
            case "@bot_id" -> (bot != null) ? bot.getId() : null;
            case "@pet_id" -> (pet != null) ? pet.getId() : null;
            case "@pet_owner_id" -> (pet != null) ? pet.getUserId() : null;
            case WiredHabbiconVariables.HABBICON -> WiredHabbiconVariables.read(room, roomUnit);
            case String transaction
            when WiredTransactionVariables.isUserKey(transaction) ->
                WiredTransactionVariables.read(room, user, transaction);
            case String smart
            when WiredSmartVariables.isUserKey(smart) -> WiredSmartVariables.readUserValue(pet, smart);
            default -> null;
        };
    }

    public static boolean writeUserValue(Room room, RoomUnit roomUnit, String key, int value) {
        Boolean instantOverride = USER_MOVE_INSTANT_OVERRIDE.get();

        if (instantOverride != null) {
            return writeUserValue(
                    room, roomUnit, key, value, WiredUserMovementHelper.DEFAULT_ANIMATION_DURATION, instantOverride);
        }

        return writeUserValue(room, roomUnit, key, value, WiredUserMovementHelper.DEFAULT_ANIMATION_DURATION, false);
    }

    public static boolean writeUserValue(
            Room room, RoomUnit roomUnit, String key, int value, int animationDuration, boolean noAnimation) {
        if (room == null || roomUnit == null) {
            return false;
        }

        String normalized = normalizeKey(key);

        if (stageUserMoveIfPossible(room, roomUnit, normalized, value, animationDuration, noAnimation)) {
            return true;
        }

        Integer previousValue = readUserValue(room, roomUnit, normalized);
        boolean written = applyUserValue(room, roomUnit, normalized, value, animationDuration, noAnimation);
        if (written)
            emitUserChange(room, roomUnit, normalized, previousValue, readUserValue(room, roomUnit, normalized));
        return written;
    }

    private static boolean applyUserValue(
            Room room, RoomUnit roomUnit, String normalized, int value, int animationDuration, boolean noAnimation) {
        return switch (normalized) {
            case "@position_x" -> moveUserTo(room, roomUnit, value, roomUnit.getY(), animationDuration, noAnimation);
            case "@position_y" -> moveUserTo(room, roomUnit, roomUnit.getX(), value, animationDuration, noAnimation);
            // AIR's packed position, x << 8 | y: one move to both.
            case "@position" ->
                moveUserTo(room, roomUnit, positionX(value), positionY(value), animationDuration, noAnimation);
            case "@direction" -> {
                RoomUserRotation rotation = RoomUserRotation.fromValue(value);
                yield WiredUserMovementHelper.updateUserDirection(room, roomUnit, rotation, rotation);
            }
            case "@altitude" -> {
                roomUnit.setZ(value / 100.0);
                roomUnit.setPreviousLocationZ(value / 100.0);
                roomUnit.statusUpdate(true);
                room.sendComposer(new polaris.messages.outgoing.rooms.users.RoomUserStatusComposer(roomUnit).compose());
                yield true;
            }
            case "@effect_id" -> {
                if (value < 0) yield false;
                room.giveEffect(roomUnit, value, Integer.MAX_VALUE);
                yield true;
            }
            case "@wired_effect" ->
                room.getPet(roomUnit) == null
                        && WiredUserEffects.isAllowed(room, value)
                        && WiredUserEffects.give(room, roomUnit, value);
            case WiredHabbiconVariables.HABBICON -> WiredHabbiconVariables.write(room, roomUnit, value);
            case "@handitem_id" -> {
                User user = room.getUser(roomUnit);
                if (value < 0) yield false;
                if (user == null) room.giveHandItem(roomUnit, value);
                else room.giveHandItem(user, value);
                yield true;
            }
            case "@player_score" -> {
                User user = room.getUser(roomUnit);
                GamePlayer player = user == null || user.getUserInfo() == null
                        ? null
                        : user.getUserInfo().getGamePlayer();
                if (player == null || value < 0 || user.getUserInfo().getCurrentGame() == null) yield false;
                synchronized (player) {
                    long difference = (long) value - player.getScore();
                    if (difference < Integer.MIN_VALUE || difference > Integer.MAX_VALUE) yield false;
                    player.addScore((int) difference, true);
                    yield player.getScore() == value;
                }
            }
            case "@team_score" -> {
                User user = room.getUser(roomUnit);
                Game game = resolveTeamGame(room, user);
                GamePlayer player = user == null || user.getUserInfo() == null
                        ? null
                        : user.getUserInfo().getGamePlayer();
                yield game != null && player != null && setTeamScore(game.getTeam(player.getTeamColor()), value);
            }
            default -> false;
        };
    }

    public static UserMoveInstantScope beginUserMoveInstantOverride(boolean instant) {
        Boolean previousValue = USER_MOVE_INSTANT_OVERRIDE.get();
        USER_MOVE_INSTANT_OVERRIDE.set(instant);
        return new UserMoveInstantScope(previousValue);
    }

    /**
     * Placement writes (@position.x/y, @rotation, @altitude) made inside this scope move the furni
     * through the wired movement path of the given box: animated, with the stack's carry, physics,
     * animation time and curve add-ons. Outside it they place the furni directly.
     */
    public static FurniMoveScope beginWiredFurniMove(UserItem stackItem, WiredContext ctx) {
        FurniMoveOrigin previous = FURNI_MOVE_ORIGIN.get();
        FURNI_MOVE_ORIGIN.set((stackItem != null && ctx != null) ? new FurniMoveOrigin(stackItem, ctx) : null);
        return new FurniMoveScope(previous);
    }

    public static UserMoveBatchScope beginUserMoveBatch() {
        Integer previousDepth = USER_MOVE_BATCH_DEPTH.get();
        int nextDepth = (previousDepth == null) ? 1 : (previousDepth + 1);
        USER_MOVE_BATCH_DEPTH.set(nextDepth);

        if (nextDepth == 1) {
            USER_MOVE_BATCH.set(new UserMoveBatch());
        }

        return new UserMoveBatchScope(previousDepth);
    }

    static void clearThreadLocalsForCurrentThread() {
        USER_MOVE_INSTANT_OVERRIDE.remove();
        FURNI_MOVE_ORIGIN.remove();
        USER_MOVE_BATCH.remove();
        USER_MOVE_BATCH_DEPTH.remove();
    }

    public static Integer readFurniValue(Room room, UserItem item, String key) {
        if (room == null || item == null) {
            return null;
        }

        String normalized = normalizeKey(key);

        return switch (normalized) {
            case "~teleport.target_id" -> item.getTeleportTargetId();
            case BuildersClubPalette.RGB,
                    BuildersClubPalette.RED,
                    BuildersClubPalette.GREEN,
                    BuildersClubPalette.BLUE -> BuildersClubPalette.read(item, normalized);
            case String smart
            when WiredSmartVariables.isFurniKey(smart) -> WiredSmartVariables.readFurniValue(item, smart);
            // A wall item's id is negative, as AIR picks it; a Builders Club floor furni's is the id the client
            // knows it by.
            case "@id" ->
                (item.getBaseItem() != null && item.getBaseItem().getType() == FurnitureType.WALL)
                        ? -item.getId()
                        : BuildersClubItemIds.toWire(item.getId());
            case "@class_id" ->
                (item.getBaseItem() != null) ? item.getBaseItem().getId() : null;
            // The height it has now: a multi-height furni's current setting, not its base height.
            case "@height" -> (item.getBaseItem() != null) ? (int) Math.round(Item.getCurrentHeight(item) * 100) : null;
            case "@state" -> parseInteger(item.getExtradata());
            case "@position_x" -> (int) item.getX();
            case "@position_y" -> (int) item.getY();
            case "@position" -> packPosition(item.getX(), item.getY());
            // The rotation as a position in the furni's list of directions, not the raw rotation (observed on AIR).
            case "@occupation" -> (packPosition(item.getX(), item.getY()) << 8) | (rotationIndex(item) & 0xFF);
            case "@rotation" -> rotationIndex(item);
            case "@altitude" -> (int) Math.round(item.getZ() * 100);
            case "@is_invisible" -> 0;
            // 2 a temporary furni, 1 a Builders Club one, 0 one the room owns (observed on AIR).
            case "@type" -> item.isTemporary() ? 2 : isBuildersClub(item) ? 1 : 0;
            case "@is_stackable" ->
                (item.getBaseItem() != null && item.getBaseItem().allowStack()) ? 1 : 0;
            case "@can_stand_on" ->
                (item.getBaseItem() != null && item.getBaseItem().allowWalk()) ? 1 : 0;
            case "@can_sit_on" ->
                (item.getBaseItem() != null && item.getBaseItem().allowSit()) ? 1 : 0;
            case "@can_lay_on" ->
                (item.getBaseItem() != null && item.getBaseItem().allowLay()) ? 1 : 0;
            case "@wallitem_offset" ->
                ((item.getBaseItem() != null)
                                && item.getBaseItem().getType() == FurnitureType.WALL
                                && item.getWallPosition() != null
                                && !item.getWallPosition().trim().isEmpty())
                        ? 1
                        : 0;
            case "@dimensions.x" ->
                (item.getBaseItem() != null) ? (int) item.getBaseItem().getWidth() : null;
            case "@dimensions.y" ->
                (item.getBaseItem() != null) ? (int) item.getBaseItem().getLength() : null;
            case "@owner_id" -> item.getUserId();
            case "@gravity" -> room.getWiredRuntime().isGravityEnabled(item) ? 1 : 0;
            case "@opacity" -> room.getWiredRuntime().globalOpacity(item);
            case WiredProjectileFlight.POSITION,
                    WiredProjectileFlight.POSITION_X,
                    WiredProjectileFlight.POSITION_Y,
                    WiredProjectileFlight.POSITION_ALTITUDE,
                    WiredProjectileFlight.IS_TRAVELING,
                    WiredProjectileFlight.TILES_TRAVELED,
                    WiredProjectileFlight.FURNI_COLLISIONS,
                    WiredProjectileFlight.USER_COLLISIONS ->
                (room.getWiredRuntime() != null)
                        ? room.getWiredRuntime().getProjectileFlights().read(item, normalized)
                        : null;
            default -> null;
        };
    }

    /** A Builders Club furni in a loaded room has a wire id of its own, so this needs no database. */
    private static boolean isBuildersClub(UserItem item) {
        return BuildersClubItemIds.toWire(item.getId()) != item.getId();
    }

    public static boolean writeFurniValue(Room room, UserItem item, String key, int value) {
        if (room == null || !hasFurniValue(item, key)) return false;

        Integer previousValue = readFurniValue(room, item, key);
        boolean written = applyFurniValue(room, item, key, value);
        if (written) emitInternalChange(room, null, item, 1, key, previousValue, readFurniValue(room, item, key));
        return written;
    }

    private static boolean applyFurniValue(Room room, UserItem item, String key, int value) {
        if (room == null || item == null) {
            return false;
        }

        String normalized = normalizeKey(key);

        if ("@state".equals(normalized)) {
            Integer next = furniStateWrite(item, value);
            if (next == null) {
                return false;
            }
            item.setExtradata(String.valueOf(next));
            room.updateItemState(item);
            return true;
        }

        // Opacity applies to wall items too, so it is handled before the floor-only guard.
        if ("@opacity".equals(normalized)) {
            return room.getWiredRuntime().setGlobalOpacity(room, item, value);
        }

        if (item.getBaseItem() == null || item.getBaseItem().getType() != FurnitureType.FLOOR) {
            return false;
        }

        return switch (normalized) {
            case "@gravity" -> room.getWiredRuntime().setGravityEnabled(item, value != 0);
            case "@position_x" -> moveFurniTo(room, item, value, item.getY(), item.getRotation(), item.getZ());
            case "@position_y" -> moveFurniTo(room, item, item.getX(), value, item.getRotation(), item.getZ());
            // AIR's packed position (x << 8 | y) and occupation (x << 16 | y << 8 | rotation): one move each.
            case "@position" ->
                moveFurniTo(room, item, positionX(value), positionY(value), item.getRotation(), item.getZ());
            case "@occupation" -> writeFurniOccupation(room, item, value);
            case "@rotation" -> writeFurniRotation(room, item, value);
            case "@altitude" -> moveFurniTo(room, item, item.getX(), item.getY(), item.getRotation(), value / 100.0);
            case WiredSmartVariables.CLOCK_PULSE_COUNT -> WiredSmartVariables.writeClockPulses(room, item, value);
            // Builders Club furni only, into the nearest colour of its palette.
            case BuildersClubPalette.RGB,
                    BuildersClubPalette.RED,
                    BuildersClubPalette.GREEN,
                    BuildersClubPalette.BLUE -> BuildersClubPalette.write(room, item, normalized, value);
            default -> false;
        };
    }

    public static Integer readRoomValue(Room room, String key) {
        if (room == null) {
            return null;
        }

        ZonedDateTime now = WiredRoomTime.now(room);
        String normalized = normalizeKey(key);

        return switch (normalized) {
            case "@furni_count" ->
                room.getFloorItems().size() + room.getWallItems().size();
            case "@user_count" -> room.getUserCount();
            // The room's wired timer in 500 ms pulses, from the last Reset Timers (or the room load).
            case "@wired_timer" -> WiredRoomTime.pulsesSinceTimerReset(room, System.currentTimeMillis());
            case "@team_red_score" -> getTeamMetric(room, GameTeamColors.RED, true);
            case "@team_green_score" -> getTeamMetric(room, GameTeamColors.GREEN, true);
            case "@team_blue_score" -> getTeamMetric(room, GameTeamColors.BLUE, true);
            case "@team_yellow_score" -> getTeamMetric(room, GameTeamColors.YELLOW, true);
            case "@team_red_size" -> getTeamMetric(room, GameTeamColors.RED, false);
            case "@team_green_size" -> getTeamMetric(room, GameTeamColors.GREEN, false);
            case "@team_blue_size" -> getTeamMetric(room, GameTeamColors.BLUE, false);
            case "@team_yellow_size" -> getTeamMetric(room, GameTeamColors.YELLOW, false);
            case "@room_id" -> room.getId();
            case "@group_id" -> room.getGuildId();
            case "@timezone_server" -> HotelDateTimeUtil.now().getOffset().getTotalSeconds() / 60;
            case "@timezone_client" -> 0;
            case "@current_time" -> (int) now.toEpochSecond();
            case "@current_time.milliseconds_of_seconds", "@current_time.millisecond_of_second" ->
                now.getNano() / 1_000_000;
            case "@current_time.seconds_of_minute" -> now.getSecond();
            case "@current_time.minute_of_hour" -> now.getMinute();
            case "@current_time.hour_of_day" -> now.getHour();
            case "@current_time.day_of_week" -> now.getDayOfWeek().getValue();
            case "@current_time.day_of_month" -> now.getDayOfMonth();
            case "@current_time.day_of_year" -> now.getDayOfYear();
            case "@current_time.week_of_year" ->
                now.get(WeekFields.of(Locale.ITALY).weekOfWeekBasedYear());
            case "@current_time.month_of_year" -> now.getMonthValue();
            case "@current_time.year" -> now.getYear();
            default -> null;
        };
    }

    public static Integer readContextValue(WiredContext ctx, String key) {
        if (ctx == null) {
            return null;
        }

        String normalized = normalizeKey(key);

        if (normalized.startsWith("@event.variable_update.")) {
            Long value = readVariableUpdate(ctx, normalized);
            return value == null || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE ? null : value.intValue();
        }

        Long arrayValue = readArrayContextValue(ctx, normalized);
        if (arrayValue != null || normalized.startsWith("@array.")) {
            return arrayValue == null
                    ? null
                    : (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, arrayValue));
        }

        return switch (normalized) {
            case "@selector_furni_count" ->
                countIterable(ctx.targets() != null ? ctx.targets().items() : null);
            case "@selector_user_count" ->
                countIterable(ctx.targets() != null ? ctx.targets().users() : null);
            case "@signal_furni_count" -> ctx.event().getSignalFurniCount();
            case "@signal_user_count" -> ctx.event().getSignalUserCount();
            case "@antenna_id" -> ctx.event().getSignalChannel();
            case "@chat_type" -> ctx.event().getChatType();
            case "@chat_style" -> ctx.event().getChatStyle();
            // AIR: the room a received WIRED Link came from, 0 otherwise.
            case "@event.link.source_room_id" -> ctx.event().getLinkSourceRoomId();
            case "@event.transaction_failed.reason" ->
                ctx.event().getType() == WiredEvent.Type.TRANSACTION_FAIL
                        ? ctx.event().getTransactionFailureReason()
                        : null;
            case WiredHabbiconVariables.EVENT_HABBICON -> WiredHabbiconVariables.readEvent(ctx);
            case String complete
            when WiredTransactionVariables.COMPLETE_KEYS.contains(complete) ->
                WiredTransactionVariables.readComplete(ctx, complete);
            default -> null;
        };
    }

    /** Returns context values without narrowing 64-bit array field values used by text output. */
    public static Long readContextLongValue(WiredContext ctx, String key) {
        if (ctx == null) return null;

        String normalized = normalizeKey(key);
        if (normalized.startsWith("@event.variable_update.")) return readVariableUpdate(ctx, normalized);
        Long arrayValue = readArrayContextValue(ctx, normalized);
        if (arrayValue != null || normalized.startsWith("@array.")) return arrayValue;

        Integer value = readContextValue(ctx, normalized);
        return value != null ? value.longValue() : null;
    }

    private static Long readVariableUpdate(WiredContext ctx, String key) {
        WiredEvent event = ctx.event();
        if (event == null || !event.isScalarVariableChange()) return null;
        return switch (key) {
            case "@event.variable_update.box_id" ->
                ctx.triggerItem() == null ? null : (long) BuildersClubItemIds.toWire(ctx.triggerItem());
            case "@event.variable_update.change_type" ->
                event.isVariableCreated() ? 0L : event.isVariableDeleted() ? 2L : 1L;
            case "@event.variable_update.old_value" -> event.getOldVariableValue();
            case "@event.variable_update.new_value" -> event.getNewVariableValue();
            case "@event.variable_update.difference" -> event.getNewVariableValue() - event.getOldVariableValue();
            case "@event.variable_update.change_origin" -> (long) event.getVariableChangeOrigin();
            default -> null;
        };
    }

    public static boolean writeRoomValue(Room room, String key, int value) {
        Integer previousValue = readRoomValue(room, key);
        boolean written = applyRoomValue(room, key, value);
        if (written) emitInternalChange(room, null, null, 3, key, previousValue, readRoomValue(room, key));
        return written;
    }

    private static boolean applyRoomValue(Room room, String key, int value) {
        if (room == null || !canUseRoomDestination(key)) return false;
        GameTeamColors color =
                switch (normalizeKey(key)) {
                    case "@team_red_score" -> GameTeamColors.RED;
                    case "@team_green_score" -> GameTeamColors.GREEN;
                    case "@team_blue_score" -> GameTeamColors.BLUE;
                    case "@team_yellow_score" -> GameTeamColors.YELLOW;
                    default -> null;
                };
        Game game = resolveTeamGame(room, null);
        return game != null && color != null && setTeamScore(game.getTeam(color), value);
    }

    /** Emits explicit variable writes, including Give/Remove rights, without observing unrelated room updates. */
    public static void emitUserChange(
            Room room, RoomUnit unit, String key, Integer previousValue, Integer currentValue) {
        emitInternalChange(room, unit, null, 0, key, previousValue, currentValue);
    }

    private static void emitInternalChange(
            Room room,
            RoomUnit unit,
            UserItem item,
            int targetType,
            String key,
            Integer previousValue,
            Integer currentValue) {
        if (room == null || previousValue == null || currentValue == null) return;
        WiredEvent.VariableChangeKind kind = currentValue.equals(previousValue)
                ? WiredEvent.VariableChangeKind.UNCHANGED
                : currentValue > previousValue
                        ? WiredEvent.VariableChangeKind.INCREASED
                        : WiredEvent.VariableChangeKind.DECREASED;
        WiredManager.dispatchEffectTriggeredEvent(WiredEvent.builder(WiredEvent.Type.VARIABLE_CHANGED, room)
                .actor(unit)
                .sourceItem(item)
                .variableTargetType(targetType)
                .internalVariableKey(key)
                .variableChangeKind(kind)
                .variableValues(previousValue, currentValue)
                // A habbicon change is about the habbicon now shown (AIR @event.habbicon).
                .habbiconId(WiredHabbiconVariables.HABBICON.equals(normalizeKey(key)) ? currentValue : 0)
                .triggeredByEffect(true)
                .build());
    }

    private static boolean setTeamScore(GameTeam team, int value) {
        if (team == null || value < 0) return false;
        synchronized (team) {
            long difference = (long) value - team.getTotalScore();
            long teamScore = (long) team.getTeamScore() + difference;
            if (difference < Integer.MIN_VALUE
                    || difference > Integer.MAX_VALUE
                    || teamScore < Integer.MIN_VALUE
                    || teamScore > Integer.MAX_VALUE) return false;
            team.addTeamScore((int) difference);
            return true;
        }
    }

    private static Long readArrayContextValue(WiredContext ctx, String normalized) {
        Long captured = ctx.contextVariables().readArrayCapture(normalized, ctx);
        if (captured != null || WiredArrayRuntimeSupport.isValidCaptureProjectionPath(normalized)) return captured;
        if (ctx.event() == null || ctx.event().getArrayChange() == null) return null;

        var change = ctx.event().getArrayChange();
        return switch (normalized) {
            case "@array.change_type" -> (long) change.changeType();
            case "@array.index" -> (long) change.index();
            case "@array.source_index" -> (long) change.sourceIndex();
            case "@array.destination_index" -> (long) change.destinationIndex();
            case "@array.field_index" -> (long) (change.fieldId() > 0 ? change.fieldId() : -1);
            case "@array.old_value" -> change.oldValue();
            case "@array.new_value" -> change.newValue();
            case "@array.old_length" -> (long) change.oldLength();
            case "@array.new_length" -> (long) change.newLength();
            default -> null;
        };
    }

    private static Integer getUserTypeValue(User user, Bot bot, Pet pet) {
        if (user != null) return 1;
        if (pet != null) return 2;
        if (bot != null) return 4;
        return null;
    }

    private static Integer getGenderValue(User user, Bot bot) {
        UserGender gender = null;

        if (user != null && user.getUserInfo() != null) {
            gender = user.getUserInfo().getGender();
        } else if (bot != null) {
            gender = bot.getGender();
        }

        if (gender == null) {
            return -1;
        }

        return (gender == UserGender.F) ? 1 : 0;
    }

    private static Integer getUserTeamScore(Room room, User user) {
        if (room == null
                || user == null
                || user.getUserInfo() == null
                || user.getUserInfo().getGamePlayer() == null) {
            return null;
        }

        Game game = resolveTeamGame(room, user);
        GamePlayer gamePlayer = user.getUserInfo().getGamePlayer();

        if (game == null || gamePlayer.getTeamColor() == null) {
            return gamePlayer.getScore();
        }

        GameTeam team = game.getTeam(gamePlayer.getTeamColor());
        return (team != null) ? team.getTotalScore() : gamePlayer.getScore();
    }

    private static Integer getTeamColorId(int effectId) {
        TeamEffectData data = getTeamEffectData(effectId);
        return (data != null) ? data.colorId : null;
    }

    private static Integer getTeamTypeId(int effectId) {
        TeamEffectData data = getTeamEffectData(effectId);
        return (data != null) ? data.typeId : null;
    }

    private static TeamEffectData getTeamEffectData(int effectId) {
        if (effectId <= 0) {
            return null;
        }

        if (effectId >= 223 && effectId <= 226) return new TeamEffectData(effectId - 222, 0);
        if (effectId >= 33 && effectId <= 36) return new TeamEffectData(effectId - 32, 1);
        if (effectId >= 40 && effectId <= 43) return new TeamEffectData(effectId - 39, 2);

        return null;
    }

    private static int getTeamMetric(Room room, GameTeamColors color, boolean score) {
        Game game = resolveTeamGame(room, null);
        if (game == null || color == null) {
            return 0;
        }

        GameTeam team = game.getTeam(color);
        if (team == null) {
            return 0;
        }

        return score ? team.getTotalScore() : team.getMembers().size();
    }

    private static Game resolveTeamGame(Room room, User user) {
        if (room == null) {
            return null;
        }

        if (user != null && user.getUserInfo() != null && user.getUserInfo().getCurrentGame() != null) {
            Game game = room.getGame(user.getUserInfo().getCurrentGame());
            if (game != null) {
                return game;
            }
        }

        Game game = room.getGame(polaris.hotel.games.battlebanzai.BattleBanzaiGame.class);
        if (game != null) {
            return game;
        }

        game = room.getGame(polaris.hotel.games.freeze.FreezeGame.class);
        if (game != null) {
            return game;
        }

        return room.getGame(polaris.hotel.games.wired.WiredGame.class);
    }

    private static boolean hasRoomEntryMethod(User user) {
        if (user == null || user.getUserInfo() == null) {
            return false;
        }

        String roomEntryMethod = user.getUserInfo().getRoomEntryMethod();
        return roomEntryMethod != null
                && !roomEntryMethod.trim().isEmpty()
                && !"unknown".equalsIgnoreCase(roomEntryMethod);
    }

    private static Integer getRoomEntryMethodValue(User user) {
        if (user == null || user.getUserInfo() == null) {
            return null;
        }

        String roomEntryMethod = user.getUserInfo().getRoomEntryMethod();

        if (roomEntryMethod == null || roomEntryMethod.trim().isEmpty()) {
            return 0;
        }

        return switch (roomEntryMethod.trim().toLowerCase(Locale.ROOT)) {
            case "door" -> 1;
            case "teleport" -> 2;
            default -> 3;
        };
    }

    private static int parseStatusInteger(RoomUnit roomUnit, RoomUnitStatus status) {
        if (roomUnit == null || status == null || !roomUnit.hasStatus(status)) {
            return 0;
        }

        return parseInteger(roomUnit.getStatus(status));
    }

    private static boolean moveUserTo(
            Room room, RoomUnit roomUnit, int x, int y, int animationDuration, boolean noAnimation) {
        if (room == null || roomUnit == null || room.getLayout() == null) {
            return false;
        }

        RoomTile targetTile = room.getLayout().getTile((short) x, (short) y);
        if (targetTile == null || targetTile.state == RoomTileState.INVALID) {
            return false;
        }

        double targetZ = WiredUserMovementHelper.resolveUserTargetZ(room, targetTile);
        return WiredUserMovementHelper.moveUser(
                room,
                roomUnit,
                targetTile,
                targetZ,
                roomUnit.getBodyRotation(),
                roomUnit.getHeadRotation(),
                animationDuration,
                noAnimation);
    }

    private static boolean stageUserMoveIfPossible(
            Room room, RoomUnit roomUnit, String normalizedKey, int value, int animationDuration, boolean noAnimation) {
        if (room == null || roomUnit == null || normalizedKey == null) {
            return false;
        }

        if (!"@position_x".equals(normalizedKey) && !"@position_y".equals(normalizedKey)) {
            return false;
        }

        UserMoveBatch batch = USER_MOVE_BATCH.get();

        if (batch == null) {
            return false;
        }

        UserMoveBatchEntry entry = batch.entries.computeIfAbsent(
                roomUnit.getId(),
                _ -> new UserMoveBatchEntry(
                        room, roomUnit, roomUnit.getX(), roomUnit.getY(), animationDuration, noAnimation));

        entry.animationDuration = animationDuration;
        entry.noAnimation = noAnimation;

        if ("@position_x".equals(normalizedKey)) {
            entry.targetX = value;
            entry.xDirty = true;
        } else {
            entry.targetY = value;
            entry.yDirty = true;
        }

        if (entry.xDirty && entry.yDirty && !entry.noAnimation) {
            executeUserMoveBatchEntry(entry);
        }

        return true;
    }

    private static void flushUserMoveBatch(UserMoveBatch batch) {
        if (batch == null || batch.entries.isEmpty()) {
            return;
        }

        for (UserMoveBatchEntry entry : batch.entries.values()) {
            executeUserMoveBatchEntry(entry);
        }
    }

    private static void executeUserMoveBatchEntry(UserMoveBatchEntry entry) {
        if (entry == null || entry.room == null || entry.roomUnit == null || entry.room.getLayout() == null) {
            return;
        }

        if (!entry.xDirty && !entry.yDirty) {
            return;
        }

        RoomTile targetTile = entry.room.getLayout().getTile((short) entry.targetX, (short) entry.targetY);

        if (targetTile == null || targetTile.state == RoomTileState.INVALID) {
            return;
        }

        double targetZ = WiredUserMovementHelper.resolveUserTargetZ(entry.room, targetTile);

        int previousX = entry.roomUnit.getX();
        int previousY = entry.roomUnit.getY();
        boolean xChanged = entry.xDirty;
        boolean yChanged = entry.yDirty;
        boolean written = WiredUserMovementHelper.moveUser(
                entry.room,
                entry.roomUnit,
                targetTile,
                targetZ,
                entry.roomUnit.getBodyRotation(),
                entry.roomUnit.getHeadRotation(),
                entry.animationDuration,
                entry.noAnimation);

        entry.targetX = entry.roomUnit.getX();
        entry.targetY = entry.roomUnit.getY();
        entry.xDirty = false;
        entry.yDirty = false;
        if (written && xChanged) emitUserChange(entry.room, entry.roomUnit, "@position_x", previousX, entry.targetX);
        if (written && yChanged) emitUserChange(entry.room, entry.roomUnit, "@position_y", previousY, entry.targetY);
    }

    /**
     * An @rotation write: with the furni's directions from its asset, a value it lacks takes the
     * nearest direction within 45 degrees (clockwise first) and anything further is refused, as in
     * Habbo; without them the value is written as before.
     */
    /** AIR's packed {@code @position}: {@code x << 8 | y}. */
    static int packPosition(int x, int y) {
        return ((x & 0xFF) << 8) | (y & 0xFF);
    }

    static int positionX(int packed) {
        return (packed >> 8) & 0xFF;
    }

    static int positionY(int packed) {
        return packed & 0xFF;
    }

    /**
     * {@code @occupation}, {@code x << 16 | y << 8 | direction index}: moves and turns the furni in one move. An index
     * the furni does not have keeps its rotation, and the move still happens.
     */
    private static boolean writeFurniOccupation(Room room, UserItem item, int value) {
        int x = (value >> 16) & 0xFF;
        int y = (value >> 8) & 0xFF;
        int[] directions = variableDirections(item);
        int index = value & 0xFF;
        int rotation = index < directions.length ? directions[index] : item.getRotation();
        return moveFurniTo(room, item, x, y, rotation, item.getZ());
    }

    /** {@code @rotation} is a direction index: the furni turns to that direction, an index it lacks is refused. */
    private static boolean writeFurniRotation(Room room, UserItem item, int value) {
        int[] directions = variableDirections(item);
        if (value < 0 || value >= directions.length) return false;
        return moveFurniTo(room, item, item.getX(), item.getY(), directions[value], item.getZ());
    }

    private static int[] variableDirections(UserItem item) {
        int rotations = item.getBaseItem() != null ? item.getBaseItem().getRotations() : 0;
        return FurnitureDirections.of(item).variableDirections(rotations);
    }

    private static int rotationIndex(UserItem item) {
        return FurnitureDirections.indexOf(variableDirections(item), item.getRotation());
    }

    private static boolean moveFurniTo(Room room, UserItem item, int x, int y, int rotation, double z) {
        if (room == null || item == null || room.getLayout() == null) {
            return false;
        }

        RoomTile targetTile = room.getLayout().getTile((short) x, (short) y);
        if (targetTile == null || targetTile.state == RoomTileState.INVALID) {
            return false;
        }

        FurniMoveOrigin origin = FURNI_MOVE_ORIGIN.get();
        FurnitureMovementError error;

        if (origin != null) {
            // A height change from a box glides like the one outside a box (see below), at the speed of the box's
            // stack: its animation-time add-on, instant with the no-animation add-on, 500 ms without either.
            error = WiredMoveCarryHelper.moveFurni(
                    room,
                    origin.stackItem(),
                    item,
                    targetTile,
                    rotation,
                    z,
                    null,
                    !isAltitudeOnly(item, x, y, rotation, z),
                    origin.ctx());
        } else if (isAltitudeOnly(item, x, y, rotation, z)) {
            // Only the height changes (the creator tools' inspection, a variable write outside a move box): the furni
            // glides there and lifts whoever stands or sits on it in the same movement, as a wired move does. Placed
            // directly, the furni animated while its users snapped to the new height, or stayed behind until they
            // moved.
            error = WiredMoveCarryHelper.moveFurni(room, null, item, targetTile, rotation, z, null, false, null);
        } else {
            error = room.moveFurniTo(item, targetTile, rotation, z, null, true, true);
        }

        return error == FurnitureMovementError.NONE;
    }

    /** Whether a placement keeps the furni's tile and rotation and changes its height alone. */
    static boolean isAltitudeOnly(UserItem item, int x, int y, int rotation, double z) {
        return item.getX() == x
                && item.getY() == y
                && item.getRotation() == rotation
                && Double.compare(item.getZ(), z) != 0;
    }

    /**
     * The state a variable write gives a furni, or null when it is no write (observed on AIR WIN63-202610201032): a
     * value outside the furni's states sets state 0, a furni without states and a wired box or antenna are left alone,
     * and writing the state the furni already has changes nothing.
     */
    static Integer furniStateWrite(UserItem item, int value) {
        if (item == null || item.getBaseItem() == null) {
            return null;
        }

        boolean chestLid = WiredChestLid.isSteeredByWired(item);
        if ((item instanceof InteractionWired && !chestLid) || isAntenna(item)) {
            return null;
        }

        int stateCount =
                chestLid ? WiredChestLid.STATE_COUNT : item.getBaseItem().getStateCount();
        if (stateCount <= 0) {
            return null;
        }

        int next = (value < 0 || value >= stateCount) ? 0 : value;
        String current = item.getExtradata();
        if (current != null && !current.isBlank() && current.trim().equals(String.valueOf(next))) {
            return null;
        }
        return next;
    }

    private static boolean isAntenna(UserItem item) {
        return item.getBaseItem().getInteractionType() != null
                && "antenna"
                        .equalsIgnoreCase(
                                item.getBaseItem().getInteractionType().getName());
    }

    private static int parseInteger(String value) {
        try {
            return (value == null || value.trim().isEmpty()) ? 0 : Integer.parseInt(value.trim());
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    private static int countIterable(Iterable<?> values) {
        if (values == null) {
            return 0;
        }

        int count = 0;

        for (Object _ : values) {
            count++;
        }

        return count;
    }

    private static class TeamEffectData {
        final int colorId;
        final int typeId;

        TeamEffectData(int colorId, int typeId) {
            this.colorId = colorId;
            this.typeId = typeId;
        }
    }

    public static final class FurniMoveScope implements AutoCloseable {
        private final FurniMoveOrigin previous;

        private FurniMoveScope(FurniMoveOrigin previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (this.previous == null) {
                FURNI_MOVE_ORIGIN.remove();
            } else {
                FURNI_MOVE_ORIGIN.set(this.previous);
            }
        }
    }

    public static final class UserMoveInstantScope implements AutoCloseable {
        private final Boolean previousValue;
        private boolean closed;

        private UserMoveInstantScope(Boolean previousValue) {
            this.previousValue = previousValue;
        }

        @Override
        public void close() {
            if (this.closed) {
                return;
            }

            this.closed = true;

            if (this.previousValue == null) {
                USER_MOVE_INSTANT_OVERRIDE.remove();
                return;
            }

            USER_MOVE_INSTANT_OVERRIDE.set(this.previousValue);
        }
    }

    public static final class UserMoveBatchScope implements AutoCloseable {
        private final Integer previousDepth;
        private boolean closed;

        private UserMoveBatchScope(Integer previousDepth) {
            this.previousDepth = previousDepth;
        }

        @Override
        public void close() {
            if (this.closed) {
                return;
            }

            this.closed = true;

            Integer currentDepth = USER_MOVE_BATCH_DEPTH.get();

            if (currentDepth == null || currentDepth <= 1) {
                UserMoveBatch currentBatch = USER_MOVE_BATCH.get();

                if (currentBatch != null) {
                    flushUserMoveBatch(currentBatch);
                }

                USER_MOVE_BATCH.remove();

                if (this.previousDepth == null) {
                    USER_MOVE_BATCH_DEPTH.remove();
                } else {
                    USER_MOVE_BATCH_DEPTH.set(this.previousDepth);
                }

                return;
            }

            USER_MOVE_BATCH_DEPTH.set(currentDepth - 1);
        }
    }

    private static final class UserMoveBatch {
        private final java.util.LinkedHashMap<Integer, UserMoveBatchEntry> entries = new java.util.LinkedHashMap<>();
    }

    private static final class UserMoveBatchEntry {
        private final Room room;
        private final RoomUnit roomUnit;
        private int targetX;
        private int targetY;
        private int animationDuration;
        private boolean noAnimation;
        private boolean xDirty;
        private boolean yDirty;

        private UserMoveBatchEntry(
                Room room, RoomUnit roomUnit, int targetX, int targetY, int animationDuration, boolean noAnimation) {
            this.room = room;
            this.roomUnit = roomUnit;
            this.targetX = targetX;
            this.targetY = targetY;
            this.animationDuration = animationDuration;
            this.noAnimation = noAnimation;
            this.xDirty = false;
            this.yDirty = false;
        }
    }
}
