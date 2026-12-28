package polaris.hotel.items.interactions.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredDefinitionWire;
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.hotel.wiredofficial.WiredOfficialContexts;
import polaris.hotel.wiredofficial.WiredSpeechVisibility;
import polaris.hotel.wiredofficial.WiredTraxSounds;
import polaris.hotel.wiredofficial.WiredUserEffects;
import polaris.hotel.wiredofficial.WiredWalkTargets;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;

/** The twelve official boxes: editor data, save validation and what they do when they run. */
class WiredOfficialBoxesTest {
    private static final int ROOM_ID = 77;
    private static final int OWNER = 5;
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1_000);

    private MockedStatic<WiredPlatform> platform;
    private MockedStatic<WiredSourceUtil> sources;
    private final Map<String, String> config = new HashMap<>();
    private final Map<Integer, UserItem> items = new HashMap<>();
    private final List<RoomUnit> resolvedUsers = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();
    private Room room;
    private GuildManager guilds;

    @BeforeEach
    void setUp() {
        this.room = mock(Room.class);
        when(this.room.getId()).thenReturn(ROOM_ID);
        when(this.room.getOwnerId()).thenReturn(OWNER);
        when(this.room.getUserItem(anyInt())).thenAnswer(call -> this.items.get(call.<Integer>getArgument(0)));
        when(this.room.getFloorItems()).thenAnswer(_ -> new LinkedHashSet<>(this.items.values()));
        when(this.room.getWallItems()).thenReturn(Set.of());

        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getValue(anyString(), anyString()))
                .thenAnswer(call -> this.config.getOrDefault(call.getArgument(0), call.getArgument(1)));
        GameEnvironment environment = mock(GameEnvironment.class);
        RoomManager rooms = mock(RoomManager.class);
        when(rooms.getRoom(ROOM_ID)).thenReturn(this.room);
        this.guilds = mock(GuildManager.class);
        when(environment.getRoomManager()).thenReturn(rooms);
        when(environment.getGuildManager()).thenReturn(this.guilds);

        this.platform = mockStatic(WiredPlatform.class);
        this.platform.when(WiredPlatform::configuration).thenReturn(configuration);
        this.platform.when(WiredPlatform::gameEnvironment).thenReturn(environment);

        this.sources = mockStatic(WiredSourceUtil.class, Mockito.CALLS_REAL_METHODS);
        this.sources
                .when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                .thenAnswer(_ -> List.copyOf(this.resolvedUsers));
        this.sources
                .when(() -> WiredSourceUtil.resolveItems(any(WiredContext.class), anyInt(), anyCollection()))
                .thenAnswer(call -> new ArrayList<UserItem>(call.getArgument(2)));
    }

    @AfterEach
    void tearDown() {
        this.sources.close();
        this.platform.close();
    }

    // ----- helpers -----

    private static Item base(String interaction, Class<? extends UserItem> type) {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getSpriteId()).thenReturn(19_078);
        when(base.getName()).thenReturn(interaction);
        when(base.getInteractionType()).thenReturn(new ItemInteraction(interaction, type));
        return base;
    }

    private <T extends UserItem> T box(T box) {
        box.setRoomId(ROOM_ID);
        this.items.put(box.getId(), box);
        return box;
    }

    private static int id() {
        return NEXT_ID.getAndIncrement();
    }

    private UserItem furni(String name) {
        UserItem item = new InteractionDefault(id(), 1, base(name, InteractionDefault.class), "", 0, 0);
        item.setRoomId(ROOM_ID);
        this.items.put(item.getId(), item);
        return item;
    }

    private WiredSettings settings(String text, int[] picks, int... ints) {
        WiredSettings settings = new WiredSettings(ints, text, picks, 0);
        settings.setRoom(this.room);
        return settings;
    }

    private static String refusal(Runnable save) {
        return assertThrows(WiredSaveRefusedException.class, save::run).getMessage();
    }

    private static void save(WiredOfficialEffect box, WiredSettings settings) {
        try {
            assertTrue(box.saveData(settings, null));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private WiredContext context(WiredEvent event) {
        WiredContext ctx = mock(WiredContext.class);
        when(ctx.room()).thenReturn(this.room);
        when(ctx.event()).thenReturn(event);
        return ctx;
    }

    private RoomUnit player(int unitId) {
        RoomUnit unit = mock(RoomUnit.class);
        when(unit.getId()).thenReturn(unitId);
        when(unit.getRoomUnitType()).thenReturn(RoomUnitType.USER);
        User user = mock(User.class);
        GameClient client = mock(GameClient.class);
        when(user.getClient()).thenReturn(client);
        when(user.getRoomUnit()).thenReturn(unit);
        doAnswer(call -> {
                    this.sent.add(unitId + ":" + describe(call.getArgument(0)));
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));
        when(this.room.getUser(unit)).thenReturn(user);
        return unit;
    }

    private static String describe(MessageComposer composer) {
        ClientMessage body = read(composer.compose());
        return body.getMessageId() == 2303
                ? "2303(" + body.readInt() + "," + body.readInt() + ")"
                : String.valueOf(body.getMessageId());
    }

    private static ClientMessage read(ServerMessage message) {
        ByteBuf buffer = message.get();
        buffer.readInt();
        int header = buffer.readShort();
        return new ClientMessage(header, buffer);
    }

    /** What the editor opens on: the official code, the default ints and the context block. */
    private record Editor(int code, int[] intParams, int[] defaults, List<Integer> context) {}

    private Editor editor(UserItem box, WiredDefinitionWire.Holder holder, Function<ServerMessage, Void> serialize) {
        ServerMessage legacy = new ServerMessage(1);
        serialize.apply(legacy);
        ServerMessage official = new ServerMessage(2);
        WiredDefinitionWire.writeOfficial(legacy, holder, official, box);
        ByteBuf in = official.get();
        in.skipBytes(6);
        in.readInt(); // furni limit
        in.skipBytes(in.readInt() * 4);
        in.skipBytes(in.readInt() * 4);
        in.readInt(); // sprite
        in.readInt(); // id
        in.skipBytes(in.readUnsignedShort());
        int[] ints = ints(in);
        int variables = in.readInt();
        for (int i = 0; i < variables; i++) in.skipBytes(in.readUnsignedShort());
        ints(in);
        ints(in);
        int code = in.readInt();
        if (holder == WiredDefinitionWire.Holder.ACTION || holder == WiredDefinitionWire.Holder.CONDITION) {
            in.readInt(); // delay or quantifier
        }
        in.readBoolean(); // advanced
        for (int part = 0; part < 2; part++) {
            int slots = in.readInt();
            for (int slot = 0; slot < slots; slot++) ints(in);
        }
        ints(in);
        ints(in);
        in.readBoolean(); // wall furni
        if (holder == WiredDefinitionWire.Holder.CONDITION) {
            in.readByte();
            in.readBoolean();
        }
        List<Integer> context = new ArrayList<>();
        int entries = in.readInt();
        context.add(entries);
        for (int entry = 0; entry < entries; entry++) {
            int type = in.readInt();
            context.add(type);
            if (type == WiredOfficialContexts.SPEECH_VISIBILITY) {
                context.add(in.readBoolean() ? 1 : 0);
            } else if (type == WiredOfficialContexts.USER_EFFECT_IDS) {
                for (int value : ints(in)) context.add(value);
            } else if (type == WiredOfficialContexts.OWNED_GROUPS) {
                int groups = in.readInt();
                for (int i = 0; i < groups; i++) {
                    context.add(in.readInt());
                    in.skipBytes(in.readUnsignedShort());
                }
            }
        }
        int[] defaults = ints(in);
        assertFalse(in.isReadable(), "nothing after the default ints");
        return new Editor(code, ints, defaults, context);
    }

    private Editor action(WiredOfficialEffect box) {
        return this.editor(box, WiredDefinitionWire.Holder.ACTION, out -> {
            box.serializeWiredData(out, this.room);
            return null;
        });
    }

    private static int[] ints(ByteBuf in) {
        int[] values = new int[in.readInt()];
        for (int i = 0; i < values.length; i++) values[i] = in.readInt();
        return values;
    }

    private Guild guild(int guildId, int ownerId) {
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(guildId);
        when(guild.getOwnerId()).thenReturn(ownerId);
        when(guild.getName()).thenReturn("Group " + guildId);
        when(this.guilds.getGuild(guildId)).thenReturn(guild);
        return guild;
    }

    // ----- editor data -----

    @Test
    void everyBoxOpensOnItsOfficialCode() {
        assertEquals(83, this.action(this.box(newGive())).code());
        assertEquals(84, this.action(this.box(newSandbox())).code());
        assertEquals(65, this.action(this.box(newInvite())).code());
        assertEquals(66, this.action(this.box(newRemove())).code());
        assertEquals(78, this.action(this.box(newWalk())).code());
        assertEquals(77, this.action(this.box(newPet())).code());
        assertEquals(85, this.action(this.box(newTrax())).code());
        assertEquals(82, this.action(this.box(newSpeech())).code());
        assertEquals(81, this.action(this.box(newTowards())).code());

        WiredConditionUserHasUserEffect has = this.box(newHas());
        WiredConditionNotUserHasUserEffect not = this.box(newNotHas());
        WiredTriggerGroupMembership trigger = this.box(newTrigger());
        assertEquals(
                49,
                this.editor(has, WiredDefinitionWire.Holder.CONDITION, out -> {
                            has.serializeWiredData(out, this.room);
                            return null;
                        })
                        .code());
        assertEquals(
                52,
                this.editor(not, WiredDefinitionWire.Holder.CONDITION, out -> {
                            not.serializeWiredData(out, this.room);
                            return null;
                        })
                        .code());
        assertEquals(
                31,
                this.editor(trigger, WiredDefinitionWire.Holder.TRIGGER, out -> {
                            trigger.serializeWiredData(out, this.room);
                            return null;
                        })
                        .code());
    }

    @Test
    void theEffectBoxesListTheRoomsEffects() {
        this.config.put(WiredUserEffects.ALLOWED_KEY, "4, 9,x,4");
        Editor give = this.action(this.box(newGive()));
        assertEquals(List.of(1, WiredOfficialContexts.USER_EFFECT_IDS, 0, 4, 9), give.context());
        assertArrayEquals(new int[] {0, 0}, give.defaults());

        WiredConditionUserHasUserEffect has = this.box(newHas());
        Editor condition = this.editor(has, WiredDefinitionWire.Holder.CONDITION, out -> {
            has.serializeWiredData(out, this.room);
            return null;
        });
        assertEquals(List.of(1, WiredOfficialContexts.USER_EFFECT_IDS, 0, 4, 9), condition.context());
    }

    @Test
    void theGroupBoxesListTheOwnersGroups() {
        Guild second = this.guild(31, OWNER);
        Guild first = this.guild(12, OWNER);
        Guild foreign = this.guild(40, 99);
        when(this.guilds.getOwnedGuilds(OWNER)).thenReturn(new ArrayList<>(List.of(second, foreign, first)));

        assertEquals(
                List.of(1, WiredOfficialContexts.OWNED_GROUPS, 12, 31),
                this.action(this.box(newInvite())).context());
        assertEquals(
                List.of(1, WiredOfficialContexts.OWNED_GROUPS, 12, 31),
                this.action(this.box(newRemove())).context());
    }

    @Test
    void theSpeechBoxTellsWhetherAKeywordTriggerIsInTheStack() {
        Editor speech = this.action(this.box(newSpeech()));
        assertEquals(List.of(1, WiredOfficialContexts.SPEECH_VISIBILITY, 0), speech.context());
    }

    @Test
    void freshBoxesOpenOnTheirDefaults() {
        assertArrayEquals(
                new int[] {80, 0, 1, 0, 0, 0}, this.action(this.box(newTrax())).intParams());
        assertArrayEquals(new int[] {0, 1}, this.action(this.box(newTowards())).intParams());
        assertEquals(List.of(0), this.action(this.box(newWalk())).context());
    }

    // ----- save validation -----

    @Test
    void theGiveEffectBoxTakesOnlyTheRoomsEffects() {
        WiredEffectGiveUserEffect box = this.box(newGive());
        assertEquals(WiredUserEffects.INVALID_EFFECT, refusal(() -> save(box, this.settings("", new int[0], 5, 0))));
        this.config.put(WiredUserEffects.ALLOWED_KEY, "5");
        save(box, this.settings("", new int[0], 5, 0));
        assertEquals(5, box.state().intParam(0));
        save(box, this.settings("", new int[0], 0, 0));

        UserItem plain = this.furni("chair");
        WiredSettings fromFx = this.settings("", new int[] {plain.getId()}, 0, 1);
        fromFx.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED});
        assertEquals(WiredUserEffects.REQUIRE_FX_FURNI, refusal(() -> save(box, fromFx)));
    }

    @Test
    void theSandboxBoxRefusesOnlyBlockedEffects() {
        WiredEffectGiveUserEffectSandbox box = this.box(newSandbox());
        save(box, this.settings("", new int[0], 123));
        this.config.put(WiredUserEffects.SANDBOX_BLOCKED_KEY, "123");
        assertEquals(
                WiredUserEffects.INVALID_SANDBOX_EFFECT, refusal(() -> save(box, this.settings("", new int[0], 123))));
        assertEquals(
                WiredUserEffects.INVALID_SANDBOX_EFFECT, refusal(() -> save(box, this.settings("", new int[0], -2))));
    }

    @Test
    void theConditionsTakeOnlyTheRoomsEffects() {
        WiredConditionUserHasUserEffect box = this.box(newHas());
        assertEquals(WiredUserEffects.INVALID_EFFECT, refusal(() -> box.saveData(this.settings("", new int[0], 7, 0))));
        this.config.put(WiredUserEffects.ALLOWED_KEY, "7");
        assertTrue(box.saveData(this.settings("", new int[0], 7, 0)));
    }

    @Test
    void theGroupBoxesTakeOnlyTheOwnersGroups() {
        this.guild(12, OWNER);
        this.guild(40, 99);
        WiredEffectRemoveFromGroup remove = this.box(newRemove());
        WiredEffectInviteToGroup invite = this.box(newInvite());
        assertEquals(
                WiredGroupMembership.GROUP_NOT_OWNED,
                refusal(() -> save(remove, this.settings("", new int[0], 40, 0))));
        assertEquals(
                WiredGroupMembership.GROUP_NOT_OWNED, refusal(() -> save(invite, this.settings("", new int[0], 999))));
        save(remove, this.settings("", new int[0], 12, 1));
        assertEquals(
                WiredGroupMembership.GROUP_NOT_OWNED, refusal(() -> save(invite, this.settings("", new int[0], 0))));
        save(invite, this.settings("", new int[0], 12));
        assertEquals(12, remove.state().intParam(0));
        assertEquals(1, remove.state().intParam(1));
    }

    @Test
    void thePetBoxLimitsTheName() {
        WiredEffectPetMove box = this.box(newPet());
        assertEquals(
                WiredEffectPetMove.INVALID_NAME, refusal(() -> save(box, this.settings("x".repeat(33), new int[0]))));
        save(box, this.settings("  Rex  ", new int[0]));
        assertEquals("Rex", box.state().text());
    }

    @Test
    void theTraxBoxChecksItsPackAndSample() {
        WiredEffectPlayTraxSound box = this.box(newTrax());
        assertEquals(
                WiredTraxSounds.PACK_NOT_IN_ROOM,
                refusal(() -> save(box, this.settings("", new int[0], 80, 0, 1, 0, 0, 0))));
        this.furni("sound_set_80");
        assertEquals(
                WiredTraxSounds.INVALID_CONFIGURATION,
                refusal(() -> save(box, this.settings("", new int[0], 80, 0, 10, 0, 0, 0))));
        assertEquals(
                WiredTraxSounds.INVALID_CONFIGURATION,
                refusal(() -> save(box, this.settings("", new int[0], 80, 0, 1, 0, 0, 2))));
        assertEquals(
                WiredTraxSounds.INVALID_CONFIGURATION,
                refusal(() -> save(box, this.settings("", new int[0], 80, 1, 1, 0, 0, 0))));
        assertEquals(
                WiredTraxSounds.INVALID_CONFIGURATION,
                refusal(() -> save(box, this.settings("", new int[0], 99, 0, 1, 0, 0, 0))));
        save(box, this.settings("", new int[0], 80, 0, 3, 0, 0, 0));

        UserItem plain = this.furni("chair");
        WiredSettings fromFurni = this.settings("", new int[] {plain.getId()}, 0, 0, 1, 0, 1, 0);
        fromFurni.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED, WiredSourceUtil.SOURCE_TRIGGER});
        assertEquals(WiredTraxSounds.INVALID_CONFIGURATION, refusal(() -> save(box, fromFurni)));
    }

    @Test
    void theSpeechBoxTakesColoursZeroToEightAndNoDelay() {
        WiredEffectSetSpeechVisibility box = this.box(newSpeech());
        assertEquals(WiredSpeechVisibility.INVALID_COLOR, refusal(() -> save(box, this.settings("", new int[0], 9))));
        WiredSettings delayed = new WiredSettings(new int[] {8}, "", new int[0], 0, 5);
        delayed.setRoom(this.room);
        save(box, delayed);
        assertEquals(0, box.getDelay());
    }

    @Test
    void theMoveTowardsBoxChecksItsDistance() {
        WiredEffectMoveFurniTowardsTarget box = this.box(newTowards());
        String key = WiredEffectMoveFurniTowardsTarget.INVALID_DISTANCE;
        assertEquals(key, refusal(() -> save(box, this.settings("", new int[0], 0, 0))));
        assertEquals(key, refusal(() -> save(box, this.settings("", new int[0], 2, 1))));
        assertEquals(
                key,
                refusal(() ->
                        save(box, this.settings("", new int[0], 0, WiredEffectMoveFurniTowardsTarget.MAX_TILES + 1))));
        save(box, this.settings("", new int[0], 1, 3));
    }

    @Test
    void theTriggerKeepsAGroupIdOrTheRoomsGroup() {
        WiredTriggerGroupMembership box = this.box(newTrigger());
        assertTrue(box.saveData(this.settings("abc", new int[0], 1)));
        assertEquals("", box.state().text());
        when(this.room.getGuildId()).thenReturn(14);
        assertEquals(14, box.groupId(this.room));
        assertTrue(box.saveData(this.settings(" 22 ", new int[0], 3)));
        assertEquals(22, box.groupId(this.room));
        assertEquals(0, box.state().intParam(0));
    }

    // ----- runtime -----

    @Test
    void theGiveEffectBoxPutsTheEffectOnAsAWiredEffect() {
        this.config.put(WiredUserEffects.ALLOWED_KEY, "5");
        WiredEffectGiveUserEffect box = this.box(newGive());
        save(box, this.settings("", new int[0], 5, 0));
        RoomUnit unit = this.player(1);
        when(unit.getEffectId()).thenReturn(5);
        RoomUnit bot = mock(RoomUnit.class);
        when(bot.getRoomUnitType()).thenReturn(RoomUnitType.BOT);
        this.resolvedUsers.addAll(List.of(unit, bot));

        box.execute(this.context(null));

        verify(this.room).giveEffect(unit, 5, Integer.MAX_VALUE);
        verify(unit).setWiredEffect(5, 2);
        verify(this.room, never()).giveEffect(eq(bot), anyInt(), anyInt());
    }

    @Test
    void theGiveEffectBoxPicksOneFxFurniForAllUsers() {
        Set<Integer> given = new java.util.TreeSet<>();
        WiredEffectGiveUserEffect box = this.box(newGive());
        int[] picks =
                new int[] {this.effectTile(11).getId(), this.effectTile(12).getId()};
        WiredSettings settings = this.settings("", picks, 0, 1);
        settings.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED});
        save(box, settings);
        RoomUnit first = this.player(1);
        RoomUnit second = this.player(2);
        this.resolvedUsers.addAll(List.of(first, second));
        for (int run = 0; run < 60; run++) {
            List<Integer> effects = new ArrayList<>();
            doAnswer(call -> effects.add(call.getArgument(1)))
                    .when(this.room)
                    .giveEffect(any(RoomUnit.class), anyInt(), anyInt());
            box.execute(this.context(null));
            assertEquals(2, effects.size());
            assertEquals(effects.getFirst(), effects.getLast(), "every user of a run gets the same effect");
            given.addAll(effects);
        }
        assertEquals(Set.of(11, 12), given);

        WiredSettings mixed =
                this.settings("", new int[] {picks[0], this.furni("chair").getId()}, 0, 1);
        mixed.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED});
        assertEquals(WiredUserEffects.REQUIRE_FX_FURNI, refusal(() -> save(box, mixed)), "every pick must give one");
    }

    private UserItem effectTile(int effectId) {
        Item base = base("effect_tile", polaris.hotel.items.interactions.InteractionEffectTile.class);
        when(base.getEffectM()).thenReturn(effectId);
        when(base.getEffectF()).thenReturn(effectId);
        UserItem tile = new polaris.hotel.items.interactions.InteractionEffectTile(id(), 1, base, "", 0, 0);
        tile.setRoomId(ROOM_ID);
        this.items.put(tile.getId(), tile);
        return tile;
    }

    @Test
    void effectZeroTakesOffOnlyAWiredEffect() {
        RoomUnit wired = this.player(1);
        when(wired.getWiredEffectPriority()).thenReturn(2);
        RoomUnit own = this.player(2);
        when(own.getWiredEffectPriority()).thenReturn(-1);

        assertTrue(WiredUserEffects.give(this.room, wired, 0));
        assertFalse(WiredUserEffects.give(this.room, own, 0));
        verify(this.room).giveEffect(wired, 0, Integer.MAX_VALUE);
        verify(this.room, never()).giveEffect(eq(own), anyInt(), anyInt());
    }

    @Test
    void theConditionsReadTheWornEffect() {
        this.config.put(WiredUserEffects.ALLOWED_KEY, "5");
        WiredConditionUserHasUserEffect has = this.box(newHas());
        WiredConditionNotUserHasUserEffect not = this.box(newNotHas());
        has.saveData(this.settings("", new int[0], 5, 0));
        not.saveData(this.settings("", new int[0], 5, 0));
        RoomUnit unit = this.player(1);
        this.resolvedUsers.add(unit);

        when(unit.getEffectId()).thenReturn(5);
        when(unit.getWiredEffectPriority()).thenReturn(-1);
        assertFalse(has.evaluate(this.context(null)), "an effect of the user's own does not count");
        when(unit.getWiredEffectPriority()).thenReturn(2);
        assertTrue(has.evaluate(this.context(null)));
        assertFalse(not.evaluate(this.context(null)));
        when(unit.getEffectId()).thenReturn(6);
        assertFalse(has.evaluate(this.context(null)));
        assertTrue(not.evaluate(this.context(null)));
    }

    @Test
    void theTraxBoxSendsTheSampleToTheRoom() {
        this.furni("sound_set_80");
        WiredEffectPlayTraxSound box = this.box(newTrax());
        save(box, this.settings("", new int[0], 80, 0, 2, 0, 0, 0));
        RoomUnit first = this.player(1);
        RoomUnit second = this.player(2);
        User one = this.room.getUser(first);
        User two = this.room.getUser(second);
        when(this.room.getUsers()).thenReturn(List.of(one, two));

        box.execute(this.context(null));
        assertEquals(List.of("1:2303(77,738)", "2:2303(77,738)"), this.sent);

        this.sent.clear();
        save(box, this.settings("", new int[0], 80, 0, 2, 0, 0, 1));
        this.resolvedUsers.add(second);
        box.execute(this.context(null));
        assertEquals(List.of("2:2303(77,738)"), this.sent);
    }

    @Test
    void theTraxBoxStaysQuietWhenThePackLeftTheRoom() {
        UserItem set = this.furni("sound_set_80");
        WiredEffectPlayTraxSound box = this.box(newTrax());
        save(box, this.settings("", new int[0], 80, 0, 2, 0, 0, 0));
        RoomUnit first = this.player(1);
        User one = this.room.getUser(first);
        when(this.room.getUsers()).thenReturn(List.of(one));
        this.items.remove(set.getId());

        box.execute(this.context(null));
        assertTrue(this.sent.isEmpty());
    }

    @Test
    void sampleIdsFollowAir() {
        assertEquals(1, WiredTraxSounds.sampleId(1, 1));
        assertEquals(18, WiredTraxSounds.sampleId(2, 9));
        assertEquals(648, WiredTraxSounds.sampleId(72, 9));
        assertEquals(737, WiredTraxSounds.sampleId(80, 1));
        assertEquals(754, WiredTraxSounds.sampleId(81, 9));
        assertEquals(0, WiredTraxSounds.sampleId(73, 1));
        assertEquals(0, WiredTraxSounds.sampleId(1, 0));
        assertEquals(81, WiredTraxSounds.packOfSample(750));
        assertEquals(3, WiredTraxSounds.packOfSample(19));
    }

    @Test
    void theSpeechBoxLimitsTheLineToTheSelection() {
        WiredEffectSetSpeechVisibility box = this.box(newSpeech());
        save(box, this.settings("", new int[0], 4));
        RoomUnit speaker = this.player(1);
        RoomUnit listener = this.player(2);
        RoomUnit outsider = this.player(3);
        this.resolvedUsers.add(listener);
        WiredEvent says = WiredEvent.builder(WiredEvent.Type.USER_SAYS, this.room)
                .actor(speaker)
                .text("hello")
                .build();

        box.execute(this.context(says));

        assertNull(WiredSpeechVisibility.take(speaker, "other line"));
        box.execute(this.context(says));
        WiredSpeechVisibility.Visibility visibility = WiredSpeechVisibility.take(speaker, "hello");
        assertNotNull(visibility);
        assertEquals(4, visibility.color());
        assertTrue(visibility.sees(speaker, speaker));
        assertTrue(visibility.sees(listener, speaker));
        assertFalse(visibility.sees(outsider, speaker));
        assertNull(WiredSpeechVisibility.take(speaker, "hello"), "a note is taken once");

        WiredEvent enters = WiredEvent.builder(WiredEvent.Type.CUSTOM, this.room)
                .actor(speaker)
                .text("hello")
                .build();
        box.execute(this.context(enters));
        assertNull(WiredSpeechVisibility.take(speaker, "hello"), "only a spoken line is limited");
    }

    @Test
    void theTriggerFiresOnItsGroupAndChange() {
        WiredTriggerGroupMembership joined = this.box(newTrigger());
        WiredTriggerGroupMembership left = this.box(newTrigger());
        joined.saveData(this.settings("12", new int[0], 0));
        left.saveData(this.settings("12", new int[0], 1));
        WiredEvent join = WiredEvent.builder(WiredEvent.Type.CUSTOM, this.room)
                .text("group_membership:12:0")
                .build();
        WiredEvent other = WiredEvent.builder(WiredEvent.Type.CUSTOM, this.room)
                .text("group_membership:13:0")
                .build();

        assertTrue(joined.matches(null, join));
        assertFalse(left.matches(null, join));
        assertFalse(joined.matches(null, other));
        assertTrue(joined.isTriggeredByRoomUnit());
    }

    @Test
    void theRemoveBoxDoesNothingOnceTheGroupChangedHands() {
        Guild guild = this.guild(12, OWNER);
        WiredEffectRemoveFromGroup box = this.box(newRemove());
        save(box, this.settings("", new int[0], 12, 0));
        when(guild.getOwnerId()).thenReturn(99);
        RoomUnit unit = this.player(1);
        this.resolvedUsers.add(unit);
        try (MockedStatic<WiredGroupMembership> membership =
                mockStatic(WiredGroupMembership.class, Mockito.CALLS_REAL_METHODS)) {
            box.execute(this.context(null));
            membership.verify(() -> WiredGroupMembership.remove(any(), any(), Mockito.anyBoolean()), never());
        }
    }

    @Test
    void theInviteBoxHandsItsUsersToTheInvitationsWithTheLimit() {
        Guild guild = this.guild(12, OWNER);
        WiredEffectInviteToGroup box = this.box(newInvite());
        save(box, this.settings("", new int[0], 12));
        GroupInvitationManager invitations = mock(GroupInvitationManager.class);
        when(WiredPlatform.gameEnvironment().getGroupInvitationManager()).thenReturn(invitations);
        RoomUnit unit = this.player(1);
        User user = this.room.getUser(unit);
        this.resolvedUsers.add(unit);

        box.execute(this.context(null));

        ArgumentCaptor<Runnable> onLimit = ArgumentCaptor.forClass(Runnable.class);
        verify(invitations)
                .inviteByWired(Mockito.same(guild), Mockito.eq(List.of(user)), Mockito.eq(ROOM_ID), onLimit.capture());
        assertTrue(WiredGroupMembership.INVITE_SUPPORTED);
    }

    @Test
    void theRemoveBoxCancelsTheInvitationWhenAsked() {
        Guild guild = this.guild(12, OWNER);
        WiredEffectRemoveFromGroup box = this.box(newRemove());
        save(box, this.settings("", new int[0], 12, 1));
        GroupInvitationManager invitations = mock(GroupInvitationManager.class);
        when(invitations.cancelFor(12, 9)).thenReturn(true);
        when(WiredPlatform.gameEnvironment().getGroupInvitationManager()).thenReturn(invitations);
        RoomUnit unit = this.player(1);
        User user = this.room.getUser(unit);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(9);
        when(user.getUserInfo()).thenReturn(info);
        this.resolvedUsers.add(unit);

        box.execute(this.context(null));
        verify(invitations).cancelFor(12, 9);

        save(box, this.settings("", new int[0], 12, 0));
        box.execute(this.context(null));
        verify(invitations, Mockito.times(1)).cancelFor(12, 9);
        verify(this.guilds, Mockito.times(2)).getGuildMember(12, 9);
        verify(guild, never()).decreaseMemberCount();
    }

    @Test
    void thePetBoxMovesOnlyNamedPets() {
        when(this.room.getLayout()).thenReturn(mock(RoomLayout.class));
        UserItem target = this.furni("chair");
        WiredEffectPetMove box = this.box(newPet());
        WiredSettings settings = this.settings("Rex", new int[] {target.getId()});
        settings.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED});
        save(box, settings);
        RoomUnit rex = this.petUnit("Rex");
        RoomUnit max = this.petUnit("Max");
        this.resolvedUsers.addAll(List.of(rex, max));
        Int2ObjectMap<Pet> pets = new Int2ObjectOpenHashMap<>();
        pets.put(1, this.room.getPet(rex));
        pets.put(2, this.room.getPet(max));
        when(this.room.getCurrentPets()).thenReturn(pets);
        RoomTile tile = mock(RoomTile.class);
        try (MockedStatic<WiredWalkTargets> walk = mockStatic(WiredWalkTargets.class)) {
            walk.when(() -> WiredWalkTargets.randomReachableTile(any(), any(), any()))
                    .thenReturn(tile);
            box.execute(this.context(null));
        }
        assertEquals(Boolean.TRUE, rex.getCacheable().get(Pet.SENT_BY_WIRED_KEY));
        verify(rex).setGoalLocation(tile);
        verify(max, never()).setGoalLocation(any());
    }

    @Test
    void theWalkBoxMovesOnlyCameraControlledPlayers() {
        when(this.room.getLayout()).thenReturn(mock(RoomLayout.class));
        UserItem target = this.furni("chair");
        WiredEffectUserWalkToFurni box = this.box(newWalk());
        WiredSettings settings = this.settings("", new int[] {target.getId()});
        settings.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED});
        save(box, settings);
        RoomUnit controlled = this.player(1);
        when(controlled.getCacheable())
                .thenReturn(new HashMap<>(Map.of(WiredEffectUserWalkToFurni.CAMERA_CONTROLLED_KEY, true)));
        RoomUnit free = this.player(2);
        when(free.getCacheable()).thenReturn(new HashMap<>());
        this.resolvedUsers.addAll(List.of(controlled, free));
        RoomTile tile = mock(RoomTile.class);
        try (MockedStatic<WiredWalkTargets> walk = mockStatic(WiredWalkTargets.class)) {
            walk.when(() -> WiredWalkTargets.reachableTile(any(), any(), any())).thenReturn(tile);
            box.execute(this.context(null));
        }
        verify(controlled).setGoalLocation(tile);
        verify(free, never()).setGoalLocation(any());
    }

    private RoomUnit petUnit(String name) {
        RoomUnit unit = mock(RoomUnit.class);
        when(unit.getRoomUnitType()).thenReturn(RoomUnitType.PET);
        Pet pet = mock(Pet.class);
        when(pet.getName()).thenReturn(name);
        when(pet.getRoomUnit()).thenReturn(unit);
        when(unit.getCacheable()).thenReturn(new HashMap<>());
        when(this.room.getPet(unit)).thenReturn(pet);
        return unit;
    }

    // ----- boxes -----

    private static WiredEffectGiveUserEffect newGive() {
        return new WiredEffectGiveUserEffect(
                id(), 1, base("wf_act_give_user_effect", WiredEffectGiveUserEffect.class), "", 0, 0);
    }

    private static WiredEffectGiveUserEffectSandbox newSandbox() {
        return new WiredEffectGiveUserEffectSandbox(
                id(), 1, base("wf_act_give_user_effect_sandbox", WiredEffectGiveUserEffectSandbox.class), "", 0, 0);
    }

    private static WiredConditionUserHasUserEffect newHas() {
        return new WiredConditionUserHasUserEffect(
                id(), 1, base("wf_cnd_user_has_effect", WiredConditionUserHasUserEffect.class), "", 0, 0);
    }

    private static WiredConditionNotUserHasUserEffect newNotHas() {
        return new WiredConditionNotUserHasUserEffect(
                id(), 1, base("wf_cnd_not_user_has_effect", WiredConditionNotUserHasUserEffect.class), "", 0, 0);
    }

    private static WiredEffectInviteToGroup newInvite() {
        return new WiredEffectInviteToGroup(
                id(), OWNER, base("wf_act_invite_group", WiredEffectInviteToGroup.class), "", 0, 0);
    }

    private static WiredEffectRemoveFromGroup newRemove() {
        return new WiredEffectRemoveFromGroup(
                id(), OWNER, base("wf_act_remove_group", WiredEffectRemoveFromGroup.class), "", 0, 0);
    }

    private static WiredTriggerGroupMembership newTrigger() {
        return new WiredTriggerGroupMembership(
                id(), 1, base("wf_trg_group_membership", WiredTriggerGroupMembership.class), "", 0, 0);
    }

    private static WiredEffectUserWalkToFurni newWalk() {
        return new WiredEffectUserWalkToFurni(
                id(), 1, base("wf_act_user_walk_to_furni", WiredEffectUserWalkToFurni.class), "", 0, 0);
    }

    private static WiredEffectPetMove newPet() {
        return new WiredEffectPetMove(id(), 1, base("wf_act_pet_move", WiredEffectPetMove.class), "", 0, 0);
    }

    private static WiredEffectPlayTraxSound newTrax() {
        return new WiredEffectPlayTraxSound(
                id(), 1, base("wf_act_play_trax_sound", WiredEffectPlayTraxSound.class), "", 0, 0);
    }

    private static WiredEffectSetSpeechVisibility newSpeech() {
        return new WiredEffectSetSpeechVisibility(
                id(), 1, base("wf_act_set_speech_visibility", WiredEffectSetSpeechVisibility.class), "", 0, 0);
    }

    private static WiredEffectMoveFurniTowardsTarget newTowards() {
        return new WiredEffectMoveFurniTowardsTarget(
                id(), 1, base("wf_act_move_furni_towards", WiredEffectMoveFurniTowardsTarget.class), "", 0, 0);
    }

    private static void saveAs(
            WiredEffectInviteToGroup box, WiredSettings settings, polaris.hotel.gameclients.GameClient client) {
        try {
            box.saveData(settings, client);
        } catch (polaris.messages.incoming.wired.WiredSaveException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void onlyTheOwnerChangesAGroupBox() throws Exception {
        this.guild(12, OWNER);
        WiredEffectInviteToGroup box = this.box(newInvite());
        User other = mock(User.class, Mockito.RETURNS_DEEP_STUBS);
        when(other.getUserInfo().getId()).thenReturn(OWNER + 1);
        polaris.hotel.gameclients.GameClient client = mock(polaris.hotel.gameclients.GameClient.class);
        when(client.getUser()).thenReturn(other);
        assertEquals(
                WiredGroupMembership.OWNER_ONLY, refusal(() -> saveAs(box, this.settings("", new int[0], 12), client)));
        assertTrue(WiredGroupMembership.refuses(box, other));
        assertFalse(WiredGroupMembership.refuses(this.box(newPet()), other), "other boxes stay open");

        when(other.getUserInfo().getId()).thenReturn(OWNER);
        assertTrue(box.saveData(this.settings("", new int[0], 12), client));
        assertFalse(WiredGroupMembership.refuses(box, other));
    }
}
