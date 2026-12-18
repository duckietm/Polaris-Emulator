package polaris.hotel.wiredofficial;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import polaris.hotel.bots.Bot;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.games.Game;
import polaris.hotel.games.GamePlayer;
import polaris.hotel.games.GameState;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wiredofficial.WiredExtraContextMenuItem;
import polaris.hotel.items.interactions.wiredofficial.WiredTriggerClickContextMenu;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomSpecialTypes;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomFurniVariableManager;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.rooms.variables.RoomVariableManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.protocol.WiredVariableTargets;
import polaris.hotel.wiredofficial.WiredContextMenuItemData.Block;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;

/** A mocked room with real context menu items, units, furni and variables, for the context menu tests. */
final class ContextMenuRoom {
    static final String VARIABLE = "custom:500";
    static final String REFERENCE = "custom:501";
    static final String USER_VARIABLE = "custom:600";
    static final String FURNI_VARIABLE = "custom:700";

    final Room room = mock(Room.class);
    final RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
    final RoomVariableManager roomVariables = mock(RoomVariableManager.class);
    final RoomUserVariableManager userVariables = mock(RoomUserVariableManager.class);
    final RoomFurniVariableManager furniVariables = mock(RoomFurniVariableManager.class);

    final Set<InteractionWiredExtra> extras = new LinkedHashSet<>();
    final Set<InteractionWiredTrigger> triggers = new LinkedHashSet<>();
    final Set<Game> games = new LinkedHashSet<>();
    final Map<Integer, UserItem> furni = new HashMap<>();
    final Map<Integer, User> usersByIndex = new HashMap<>();
    final Map<Integer, Bot> botsByIndex = new HashMap<>();
    final Int2ObjectOpenHashMap<Pet> pets = new Int2ObjectOpenHashMap<>();

    /** Global values by box id; null value = a variable without a value. */
    final Map<Integer, Integer> globals = new HashMap<>();
    /** User values by holder then box id. */
    final Map<Integer, Map<Integer, Integer>> userValues = new HashMap<>();
    /** Furni values by furni id then box id. */
    final Map<Integer, Map<Integer, Integer>> furniValues = new HashMap<>();

    final Map<Integer, WiredVariableDefinitionInfo> definitions = new HashMap<>();

    ContextMenuRoom() {
        when(this.room.getRoomSpecialTypes()).thenReturn(this.specialTypes);
        when(this.specialTypes.getExtras()).thenReturn(this.extras);
        when(this.specialTypes.getTriggers()).thenReturn(this.triggers);
        when(this.specialTypes.getExtra(anyInt()))
                .thenAnswer(call -> this.extras.stream()
                        .filter(extra -> extra.getId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        when(this.room.getUserItem(anyInt())).thenAnswer(call -> {
            int id = call.getArgument(0);
            UserItem item = this.furni.get(id);
            if (item != null) return item;
            return this.extras.stream().filter(e -> e.getId() == id).findFirst().orElse(null);
        });
        when(this.room.getUserByRoomUnitId(anyInt()))
                .thenAnswer(call -> this.usersByIndex.get(call.<Integer>getArgument(0)));
        when(this.room.getBotByRoomUnitId(anyInt()))
                .thenAnswer(call -> this.botsByIndex.get(call.<Integer>getArgument(0)));
        when(this.room.getUser(any(RoomUnit.class)))
                .thenAnswer(call -> this.usersByIndex.values().stream()
                        .filter(user -> user.getRoomUnit() == call.getArgument(0))
                        .findFirst()
                        .orElse(null));
        when(this.room.getBot(any(RoomUnit.class)))
                .thenAnswer(call -> this.botsByIndex.values().stream()
                        .filter(bot -> bot.getRoomUnit() == call.getArgument(0))
                        .findFirst()
                        .orElse(null));
        when(this.room.getPet(any(RoomUnit.class)))
                .thenAnswer(call -> this.pets.values().stream()
                        .filter(pet -> pet.getRoomUnit() == call.getArgument(0))
                        .findFirst()
                        .orElse(null));
        when(this.room.getCurrentPets()).thenReturn(this.pets);
        when(this.room.getGames()).thenReturn(this.games);

        when(this.room.getRoomVariableManager()).thenReturn(this.roomVariables);
        when(this.room.getUserVariableManager()).thenReturn(this.userVariables);
        when(this.room.getFurniVariableManager()).thenReturn(this.furniVariables);
        when(this.roomVariables.hasVariable(anyInt()))
                .thenAnswer(call -> this.globals.containsKey(call.<Integer>getArgument(0)));
        when(this.roomVariables.getCurrentValue(anyInt())).thenAnswer(call -> {
            Integer value = this.globals.get(call.<Integer>getArgument(0));
            return value != null ? value : 0;
        });
        when(this.roomVariables.getDefinitionInfo(anyInt()))
                .thenAnswer(call -> this.definitions.get(call.<Integer>getArgument(0)));
        when(this.userVariables.hasVariable(anyInt(), anyInt()))
                .thenAnswer(call -> this.userValues
                        .getOrDefault(call.<Integer>getArgument(0), Map.of())
                        .containsKey(call.<Integer>getArgument(1)));
        when(this.userVariables.getCurrentValue(anyInt(), anyInt())).thenAnswer(call -> {
            Integer value = this.userValues
                    .getOrDefault(call.<Integer>getArgument(0), Map.of())
                    .get(call.<Integer>getArgument(1));
            return value != null ? value : 0;
        });
        when(this.userVariables.getDefinitionInfo(anyInt()))
                .thenAnswer(call -> this.definitions.get(call.<Integer>getArgument(0)));
        when(this.furniVariables.hasVariable(anyInt(), anyInt()))
                .thenAnswer(call -> this.furniValues
                        .getOrDefault(call.<Integer>getArgument(0), Map.of())
                        .containsKey(call.<Integer>getArgument(1)));
        when(this.furniVariables.getCurrentValue(anyInt(), anyInt())).thenAnswer(call -> {
            Integer value = this.furniValues
                    .getOrDefault(call.<Integer>getArgument(0), Map.of())
                    .get(call.<Integer>getArgument(1));
            return value != null ? value : 0;
        });
        when(this.furniVariables.getDefinitionInfo(anyInt()))
                .thenAnswer(call -> this.definitions.get(call.<Integer>getArgument(0)));
    }

    // ---------------------------------------------------------------- variables

    /** A variable definition: valued or not, needing a running stack or not. */
    void define(int boxId, boolean hasValue, boolean requiresExecutionContext) {
        this.definitions.put(
                boxId,
                new WiredVariableDefinitionInfo(
                        boxId, "v" + boxId, hasValue, 0, false, false, false, requiresExecutionContext));
    }

    /** A valued global variable {@code custom:<boxId>} with {@code value}. */
    void global(int boxId, int value) {
        this.define(boxId, true, false);
        this.globals.put(boxId, value);
    }

    /** A valued user variable {@code custom:<boxId>} held by a user (holder = user id) with {@code value}. */
    void userValue(User user, int boxId, int value) {
        this.define(boxId, true, false);
        this.userValues
                .computeIfAbsent(user.getUserInfo().getId(), _ -> new HashMap<>())
                .put(boxId, value);
    }

    /** A valued furni variable held by a furni. */
    void furniValue(UserItem item, int boxId, int value) {
        this.define(boxId, true, false);
        this.furniValues.computeIfAbsent(item.getId(), _ -> new HashMap<>()).put(boxId, value);
    }

    // ---------------------------------------------------------------- units

    User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        GameClient client = mock(GameClient.class);
        RoomUnit unit = new RoomUnit();
        unit.setId(id);
        unit.setRoomUnitType(RoomUnitType.USER);
        when(info.getId()).thenReturn(id);
        when(info.getUsername()).thenReturn("user" + id);
        when(info.getCurrentRoom()).thenReturn(this.room);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getRoomUnit()).thenReturn(unit);
        when(user.getClient()).thenReturn(client);
        when(client.getUser()).thenReturn(user);
        this.usersByIndex.put(id, user);
        return user;
    }

    /** Puts the user in team {@code color} of a game of the room. */
    void team(User user, GameTeamColors color) {
        GamePlayer player = mock(GamePlayer.class);
        when(player.getTeamColor()).thenReturn(color);
        when(user.getUserInfo().getGamePlayer()).thenReturn(player);
    }

    /** A game of the room in {@code state}. */
    void game(GameState state) {
        Game game = mock(Game.class);
        when(game.getState()).thenReturn(state);
        this.games.add(game);
    }

    RoomUnit bot(int index) {
        Bot bot = mock(Bot.class);
        RoomUnit unit = new RoomUnit();
        unit.setId(index);
        unit.setRoomUnitType(RoomUnitType.BOT);
        when(bot.getRoomUnit()).thenReturn(unit);
        this.botsByIndex.put(index, bot);
        return unit;
    }

    RoomUnit pet(int index, int ownerId) {
        Pet pet = mock(Pet.class);
        RoomUnit unit = new RoomUnit();
        unit.setId(index);
        unit.setRoomUnitType(RoomUnitType.PET);
        when(pet.getRoomUnit()).thenReturn(unit);
        when(pet.getUserId()).thenReturn(ownerId);
        this.pets.put(index, pet);
        return unit;
    }

    // ---------------------------------------------------------------- furni

    UserItem floor(int id) {
        return this.furni(id, FurnitureType.FLOOR);
    }

    UserItem wall(int id) {
        return this.furni(id, FurnitureType.WALL);
    }

    private UserItem furni(int id, FurnitureType type) {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(type);
        UserItem item = mock(UserItem.class);
        when(item.getId()).thenReturn(id);
        when(item.getBaseItem()).thenReturn(base);
        this.furni.put(id, item);
        return item;
    }

    // ---------------------------------------------------------------- wired

    static Item base(String interaction, Class<? extends UserItem> type) {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getSpriteId()).thenReturn(19_104);
        when(base.getName()).thenReturn(interaction);
        when(base.getInteractionType()).thenReturn(new ItemInteraction(interaction, type));
        return base;
    }

    /** A context menu item placed in the room (not configured). */
    WiredExtraContextMenuItem item(int id, double z) {
        WiredExtraContextMenuItem item = new WiredExtraContextMenuItem(
                id, 1, base("wf_xtra_context_menu_item", WiredExtraContextMenuItem.class), "", 0, 0);
        item.setZ(z);
        this.extras.add(item);
        return item;
    }

    /** A context menu item saved with {@code edit}. */
    WiredExtraContextMenuItem item(int id, double z, Edit edit) {
        WiredExtraContextMenuItem item = this.item(id, z);
        item.saveData(edit.settings(this.room), null);
        return item;
    }

    WiredTriggerClickContextMenu trigger(int id) {
        WiredTriggerClickContextMenu trigger = new WiredTriggerClickContextMenu(
                id, 1, base("wf_trg_click_context_menu", WiredTriggerClickContextMenu.class), "", 0, 0);
        this.triggers.add(trigger);
        return trigger;
    }

    /** The settings of one add-on save, as AIR's editor sends them. */
    static final class Edit {
        final int[] ints = WiredContextMenuItemData.defaultIntParams();
        final String[] variables = new String[WiredContextMenuItemData.VARIABLE_COUNT];
        final int[] userSources = new int[WiredContextMenuItemData.VARIABLE_COUNT];
        String text;

        Edit(String buttonId, String buttonText) {
            this.text = buttonId + "\t" + buttonText;
            java.util.Arrays.fill(this.variables, "n");
        }

        static Edit user(String buttonId, String buttonText) {
            return new Edit(buttonId, buttonText);
        }

        static Edit furni(String buttonId, String buttonText) {
            Edit edit = new Edit(buttonId, buttonText);
            edit.ints[0] = WiredContextMenuItemData.MENU_FURNI;
            return edit;
        }

        Edit set(int index, int value) {
            this.ints[index] = value;
            return this;
        }

        /** Predicate {@code index} of {@code block}: mode, variable on target, compare to a constant. */
        Edit predicate(Block block, int index, int mode, int target, String token, int comparator, int constant) {
            int b = block == Block.VISIBILITY ? 0 : 1;
            int offset = 1 + (b + 2 * index) * 7;
            this.ints[offset] = 1;
            this.ints[offset + 1] = mode;
            this.ints[offset + 2] = target;
            this.ints[offset + 3] = comparator;
            this.ints[offset + 4] = WiredContextMenuItemData.REFERENCE_CONSTANT;
            this.ints[offset + 5] = constant;
            this.ints[offset + 6] = WiredVariableTargets.OFFICIAL_GLOBAL;
            this.variables[2 * b + 4 * index] = token;
            return this;
        }

        /** Makes predicate {@code index} of {@code block} compare to a variable instead of a constant. */
        Edit reference(Block block, int index, int target, String token) {
            int b = block == Block.VISIBILITY ? 0 : 1;
            int offset = 1 + (b + 2 * index) * 7;
            this.ints[offset + 4] = WiredContextMenuItemData.REFERENCE_VARIABLE;
            this.ints[offset + 6] = target;
            this.variables[2 * b + 4 * index + 1] = token;
            return this;
        }

        /** The user source of the predicate's variable (0 viewer, 11 clicked user). */
        Edit source(Block block, int index, int source) {
            int b = block == Block.VISIBILITY ? 0 : 1;
            this.userSources[2 * b + 4 * index] = source;
            return this;
        }

        WiredSettings settings(Room room) {
            WiredSettings settings = new WiredSettings(this.ints.clone(), this.text, new int[0], 0);
            settings.setVariableIds(this.variables.clone());
            settings.setUserSourceTypes(this.userSources.clone());
            settings.setRoom(room);
            return settings;
        }

        WiredContextMenuItemData data() {
            return WiredContextMenuItemData.fromSave(this.ints, this.text, this.variables, this.userSources);
        }
    }

    // ---------------------------------------------------------------- packets

    /** Records what a user's client is sent. */
    static List<MessageComposer> sent(User user) {
        List<MessageComposer> sent = new ArrayList<>();
        GameClient client = user.getClient();
        doAnswer(call -> {
                    sent.add(call.getArgument(0));
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));
        return sent;
    }

    /** The body of a composed packet, header read. */
    static ClientMessage read(MessageComposer composer) {
        ServerMessage message = composer.compose();
        ByteBuf buffer = message.get();
        buffer.readInt();
        int header = buffer.readShort();
        return new ClientMessage(header, buffer);
    }
}
