package polaris.hotel.items.interactions.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.rooms.variables.RoomVariableManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredTriggerType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredValueVariable;
import polaris.hotel.wired.protocol.WiredDefinitionWire;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredCinematicOperation;
import polaris.hotel.wiredofficial.WiredCinematicSpeech;
import polaris.hotel.wiredofficial.WiredWalkTargets;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.wiredofficial.CinematicOperationsComposer;

/** The thirteen cinematic boxes: editor codes, save normalization and refusals, the operations they send. */
class WiredCinematicBoxesTest {
    private static final int ROOM_ID = 8_181;
    private static final int SELECTOR = WiredSourceUtil.SOURCE_SELECTOR;
    private static final AtomicInteger NEXT_ID = new AtomicInteger(5_000);

    private MockedStatic<WiredPlatform> platform;
    private MockedStatic<WiredSourceUtil> sources;
    private final Map<Integer, UserItem> items = new HashMap<>();
    /** The units each user source resolves to; the trigger source gives the viewer. */
    private final Map<Integer, List<RoomUnit>> usersBySource = new HashMap<>();

    private final Map<Integer, List<WiredCinematicOperation>> sent = new HashMap<>();
    private final Map<Integer, WiredVariableDefinitionInfo> definitions = new HashMap<>();
    private Room room;
    private RoomUserVariableManager userVariables;
    private RoomVariableManager roomVariables;
    private User viewer;

    @BeforeEach
    void setUp() {
        this.room = mock(Room.class);
        when(this.room.getId()).thenReturn(ROOM_ID);
        when(this.room.getUserItem(anyInt())).thenAnswer(call -> this.items.get(call.<Integer>getArgument(0)));
        when(this.room.getFloorItems()).thenAnswer(_ -> new LinkedHashSet<>(this.items.values()));
        when(this.room.getWallItems()).thenReturn(Set.of());
        this.userVariables = mock(RoomUserVariableManager.class);
        this.roomVariables = mock(RoomVariableManager.class);
        when(this.room.getUserVariableManager()).thenReturn(this.userVariables);
        when(this.room.getRoomVariableManager()).thenReturn(this.roomVariables);
        when(this.userVariables.getDefinitionInfo(anyInt()))
                .thenAnswer(call -> this.definitions.get(call.<Integer>getArgument(0)));
        when(this.roomVariables.getDefinitionInfo(anyInt()))
                .thenAnswer(call -> this.definitions.get(call.<Integer>getArgument(0)));

        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getValue(anyString(), anyString())).thenAnswer(call -> call.getArgument(1));
        GameEnvironment environment = mock(GameEnvironment.class);
        RoomManager rooms = mock(RoomManager.class);
        when(rooms.getRoom(ROOM_ID)).thenReturn(this.room);
        when(environment.getRoomManager()).thenReturn(rooms);
        this.platform = mockStatic(WiredPlatform.class);
        this.platform.when(WiredPlatform::configuration).thenReturn(configuration);
        this.platform.when(WiredPlatform::gameEnvironment).thenReturn(environment);

        this.sources = mockStatic(WiredSourceUtil.class, Mockito.CALLS_REAL_METHODS);
        this.sources
                .when(() -> WiredSourceUtil.resolveUsers(any(WiredContext.class), anyInt()))
                .thenAnswer(
                        call -> List.copyOf(this.usersBySource.getOrDefault(call.<Integer>getArgument(1), List.of())));
        this.sources
                .when(() -> WiredSourceUtil.resolveItems(any(WiredContext.class), anyInt(), anyCollection()))
                .thenAnswer(call -> new ArrayList<UserItem>(call.getArgument(2)));

        this.viewer = this.player(1);
        this.usersBySource.put(WiredSourceUtil.SOURCE_TRIGGER, List.of(this.viewer.getRoomUnit()));
    }

    @AfterEach
    void tearDown() {
        WiredCinematic.drop(this.room);
        this.sources.close();
        this.platform.close();
    }

    // ----- helpers -----

    private static Item base(String interaction, Class<? extends UserItem> type) {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getSpriteId()).thenReturn(19_070);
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

    private UserItem furni(short x, short y, double z) {
        UserItem item = new InteractionDefault(id(), 1, base("chair", InteractionDefault.class), "", 0, 0);
        item.setRoomId(ROOM_ID);
        item.setX(x);
        item.setY(y);
        item.setZ(z);
        this.items.put(item.getId(), item);
        return item;
    }

    /** A player with a real room unit whose client records the cinematic operations it is sent. */
    private User player(int unitId) {
        RoomUnit unit = Mockito.spy(new RoomUnit());
        unit.setId(unitId);
        unit.setRoomUnitType(RoomUnitType.USER);
        Mockito.doNothing().when(unit).setGoalLocation(any(RoomTile.class));
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(unitId);
        when(info.getUsername()).thenReturn("player" + unitId);
        GameClient client = mock(GameClient.class);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getRoomUnit()).thenReturn(unit);
        when(user.getClient()).thenReturn(client);
        doAnswer(call -> {
                    MessageComposer composer = call.getArgument(0);
                    if (composer instanceof CinematicOperationsComposer) {
                        this.sent
                                .computeIfAbsent(unitId, _ -> new ArrayList<>())
                                .addAll(decode(composer));
                    }
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));
        when(this.room.getUser(unit)).thenReturn(user);
        return user;
    }

    private static List<WiredCinematicOperation> decode(MessageComposer composer) {
        ServerMessage message = composer.compose();
        ByteBuf buffer = message.get();
        buffer.readInt();
        ClientMessage body = new ClientMessage(buffer.readShort(), buffer);
        List<WiredCinematicOperation> operations = new ArrayList<>();
        try {
            assertEquals(ROOM_ID, body.readInt());
            for (int count = body.readInt(); count > 0; count--) {
                int code = body.readInt();
                int[] params = new int[body.readInt()];
                for (int i = 0; i < params.length; i++) params[i] = body.readInt();
                String text = code == WiredCinematicOperation.SPEECH ? body.readString() : "";
                operations.add(new WiredCinematicOperation(code, params, text));
            }
        } finally {
            body.release();
        }
        return operations;
    }

    private List<WiredCinematicOperation> sentTo(User user) {
        return this.sent.getOrDefault(user.getUserInfo().getId(), List.of());
    }

    private WiredCinematicOperation lastTo(User user) {
        return this.sentTo(user).getLast();
    }

    private WiredSettings settings(String text, int[] picks, int... ints) {
        WiredSettings settings = new WiredSettings(ints, text, picks, 0);
        settings.setRoom(this.room);
        return settings;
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

    private static String refusal(WiredOfficialEffect box, WiredSettings settings) {
        return assertThrows(WiredSaveRefusedException.class, () -> box.saveData(settings, null))
                .getMessage();
    }

    private static int[] kept(WiredOfficialEffect box) {
        int[] defaults = box instanceof WiredCinematicEffect cinematic ? cinematic.defaultInts() : new int[0];
        int[] values = new int[defaults.length];
        for (int i = 0; i < values.length; i++) values[i] = box.state().intParam(i);
        return values;
    }

    private WiredContext context(WiredEvent event) {
        WiredContext ctx = mock(WiredContext.class);
        when(ctx.room()).thenReturn(this.room);
        when(ctx.event()).thenReturn(event);
        return ctx;
    }

    private WiredContext context() {
        return this.context(null);
    }

    /** The official code the editor opens the box on. */
    private int code(UserItem box, WiredDefinitionWire.Holder holder) {
        ServerMessage legacy = new ServerMessage(1);
        switch (box) {
            case WiredOfficialEffect effect -> effect.serializeWiredData(legacy, this.room);
            case WiredConditionCameraControlled condition -> condition.serializeWiredData(legacy, this.room);
            case WiredTriggerSkipCamera trigger -> trigger.serializeWiredData(legacy, this.room);
            default -> throw new AssertionError(box);
        }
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
        in.skipBytes(in.readInt() * 4);
        int variables = in.readInt();
        for (int i = 0; i < variables; i++) in.skipBytes(in.readUnsignedShort());
        in.skipBytes(in.readInt() * 4);
        in.skipBytes(in.readInt() * 4);
        return in.readInt();
    }

    private void controlViewer(int... params) {
        int[] control = new int[10];
        System.arraycopy(params, 0, control, 0, params.length);
        WiredCinematic.control(this.room, this.viewer, control);
    }

    private void define(int boxId, boolean hasValue, boolean readOnly) {
        this.definitions.put(
                boxId, new WiredVariableDefinitionInfo(boxId, "v" + boxId, hasValue, 0, false, readOnly, false, false));
    }

    // ----- editor -----

    @Test
    void everyBoxOpensOnItsOfficialCode() {
        WiredDefinitionWire.Holder action = WiredDefinitionWire.Holder.ACTION;
        assertEquals(76, this.code(this.box(newControl()), action));
        assertEquals(70, this.code(this.box(newStop()), action));
        assertEquals(71, this.code(this.box(newShake()), action));
        assertEquals(72, this.code(this.box(newMove()), action));
        assertEquals(73, this.code(this.box(newFollow()), action));
        assertEquals(74, this.code(this.box(newZoom()), action));
        assertEquals(75, this.code(this.box(newFx()), action));
        assertEquals(79, this.code(this.box(newDarkness()), action));
        assertEquals(80, this.code(this.box(newSpeech()), action));
        assertEquals(86, this.code(this.box(newCloseSpeech()), action));
        assertEquals(48, this.code(this.box(newControlled()), WiredDefinitionWire.Holder.CONDITION));
        assertEquals(51, this.code(this.box(newNotControlled()), WiredDefinitionWire.Holder.CONDITION));
        assertEquals(34, this.code(this.box(newSkip()), WiredDefinitionWire.Holder.TRIGGER));
    }

    @Test
    void unsavedBoxesKeepTheOfficialDefaults() {
        assertArrayEquals(new int[] {0, 0, 0, 200, 800, 0, 0, 0, 0, 0}, kept(newControl()));
        assertArrayEquals(new int[] {800, 0}, kept(newStop()));
        assertArrayEquals(new int[] {1000, 8}, kept(newShake()));
        assertArrayEquals(new int[] {800, 1, 0}, kept(newMove()));
        assertArrayEquals(new int[] {0}, kept(newFollow()));
        assertArrayEquals(new int[] {800, 200}, kept(newZoom()));
        assertArrayEquals(new int[] {0, 1000, 50, 0}, kept(newFx()));
        assertArrayEquals(new int[] {0, 0, 80, 0, 0, 3, 0, 0, 1, 0, 0}, kept(newDarkness()));
        assertArrayEquals(new int[] {0, 0, 4000, 0, 0, 1000, 0, 0, 0, 0, 0, 0}, kept(newSpeech()));
        assertArrayEquals(new int[] {0}, kept(newCloseSpeech()));
    }

    // ----- save validation -----

    @Test
    void controlCameraSavesBooleansAndZoomRanges() {
        WiredEffectCineControlCamera box = this.box(newControl());
        save(box, this.settings("", new int[0], 5, 1, -2, 9_000, 99_000, 3, 1, 0, 7, 1));
        assertArrayEquals(new int[] {1, 0, 1, 1600, 20_000, 1, 1, 0, 1, 1}, kept(box), "chat bar needs bubbles");
        save(box, this.settings("", new int[0], 0, 1, 1, 10, -5, 0, 0, 1, 0, 0));
        assertArrayEquals(new int[] {0, 1, 1, 50, 0, 0, 0, 1, 0, 0}, kept(box));
        save(box, this.settings("", new int[0], 1));
        assertArrayEquals(new int[] {1, 0, 0, 200, 800, 0, 0, 0, 0, 0}, kept(box), "missing ints take defaults");
    }

    @Test
    void stopShakeZoomSaveTheirRanges() {
        WiredEffectCineStopCamera stop = this.box(newStop());
        save(stop, this.settings("", new int[0], 30_000, 4));
        assertArrayEquals(new int[] {20_000, 1}, kept(stop));
        save(stop, this.settings("", new int[0], -1, 0));
        assertArrayEquals(new int[] {0, 0}, kept(stop));

        WiredEffectCineCameraShake shake = this.box(newShake());
        save(shake, this.settings("", new int[0], 70_000, 0));
        assertArrayEquals(new int[] {60_000, 1}, kept(shake));
        save(shake, this.settings("", new int[0], 500, 25));
        assertArrayEquals(new int[] {500, 20}, kept(shake));

        WiredEffectCineZoomCamera zoom = this.box(newZoom());
        save(zoom, this.settings("", new int[0], 25_000, 10));
        assertArrayEquals(new int[] {20_000, 50}, kept(zoom));
        save(zoom, this.settings("", new int[0], 0, 5_000));
        assertArrayEquals(new int[] {0, 1600}, kept(zoom));
    }

    @Test
    void moveAndFollowSaveTheirOptions() {
        WiredEffectCineMoveCamera move = this.box(newMove());
        save(move, this.settings("", new int[0], 50, 9, 3));
        assertArrayEquals(new int[] {100, 1, 1}, kept(move), "unknown easing falls back to 1");
        save(move, this.settings("", new int[0], 30_000, 4, 0));
        assertArrayEquals(new int[] {20_000, 4, 0}, kept(move));

        WiredEffectCineFollowObject follow = this.box(newFollow());
        save(follow, this.settings("", new int[0], 7));
        assertArrayEquals(new int[] {1}, kept(follow));

        WiredEffectCineCloseSpeech close = this.box(newCloseSpeech());
        save(close, this.settings("", new int[0], -1));
        assertArrayEquals(new int[] {1}, kept(close));
    }

    @Test
    void cameraFxSavesKnownTypesAndDurations() {
        WiredEffectCineCameraFx fx = this.box(newFx());
        save(fx, this.settings("", new int[0], 7, 0, 150, 2));
        assertArrayEquals(new int[] {0, 1000, 100, 1}, kept(fx), "type 7 is not offered; type 0 may not stay");
        save(fx, this.settings("", new int[0], 9, 0, -3, 0));
        assertArrayEquals(new int[] {9, 0, 0, 0}, kept(fx), "blur may stay active");
        save(fx, this.settings("", new int[0], 3, 90_000, 50, 0));
        assertArrayEquals(new int[] {3, 60_000, 50, 0}, kept(fx));
        save(fx, this.settings("", new int[0], 8, 10, 50, 0));
        assertArrayEquals(new int[] {8, 1000, 50, 0}, kept(fx));
    }

    @Test
    void darknessSavesRangesAndNeedsItsVariables() {
        WiredEffectCineDarkness darkness = this.box(newDarkness());
        save(darkness, this.settings("", new int[0], 0, 0, 150, 0, 0, 40, 0, 9, 7, 3, 2));
        assertArrayEquals(new int[] {0, 0, 100, 0, 0, 25, 0, 3, 2, 1, 1}, kept(darkness));

        WiredSettings amountFromVariable = this.settings("", new int[0], 0, 1, 80, 0, 0, 3, 0, 0, 1, 0, 0);
        assertEquals(WiredEffectCineDarkness.MISSING_VARIABLE, refusal(darkness, amountFromVariable));
        WiredSettings radiusFromVariable = this.settings("", new int[0], 0, 0, 80, 0, 1, 3, 0, 0, 1, 0, 0);
        radiusFromVariable.setVariableIds(new String[] {"custom:10", "n"});
        assertEquals(WiredEffectCineDarkness.MISSING_VARIABLE, refusal(darkness, radiusFromVariable));

        // Turning darkness off reads no variable.
        save(darkness, this.settings("", new int[0], 1, 1, 80, 0, 1, 3, 0, 0, 1, 0, 0));
        WiredSettings both = this.settings("", new int[0], 0, 1, 80, 0, 1, 3, 0, 0, 1, 0, 0);
        both.setVariableIds(new String[] {"custom:10", "custom:11"});
        save(darkness, both);
        assertEquals("custom:10", darkness.state().variableId());
        assertEquals("custom:11", darkness.state().variableId2());
    }

    @Test
    void speechSavesItsOptionsAndRefusesTooMuchText() {
        WiredEffectCineSpeech speech = this.box(newSpeech());
        save(speech, this.settings("Hi %user%", new int[0], 3, 2, 500, 4, 5, 90_000, 999, 1, 7, 0, 3, 0));
        assertArrayEquals(
                new int[] {1, 1, 1000, 1, 1, 60_000, WiredEffectChangeVariableValue.OP_ASSIGN, 1, 7, 0, 1, 0},
                kept(speech));
        assertEquals("Hi %user%", speech.state().text());

        String text = "x".repeat(WiredEffectCineSpeech.MAX_TEXT);
        save(speech, this.settings(text, new int[0]));
        assertEquals(WiredEffectCineSpeech.TOO_MUCH_TEXT, refusal(speech, this.settings(text + "x", new int[0])));
    }

    @Test
    void speechWithCompletionReasonsNeedsAWritableUserVariable() {
        WiredEffectCineSpeech speech = this.box(newSpeech());
        int[] ints = {0, 0, 4000, 0, 0, 1000, WiredEffectChangeVariableValue.OP_ADD, 0, 1, 0, 0, 33};

        WiredSettings none = this.settings("", new int[0], ints);
        assertEquals(WiredEffectCineSpeech.MISSING_VARIABLE, refusal(speech, none));

        WiredSettings readOnly = this.settings("", new int[0], ints);
        readOnly.setVariableIds(new String[] {"custom:20", "n"});
        this.define(20, true, true);
        assertEquals(WiredEffectCineSpeech.MISSING_VARIABLE, refusal(speech, readOnly));

        this.define(21, true, false);
        WiredSettings writable = this.settings("", new int[0], ints);
        writable.setVariableIds(new String[] {"custom:21", "n"});
        save(speech, writable);
        assertEquals(1, speech.state().intParam(WiredEffectCineSpeech.REASONS), "unknown reason bits dropped");

        // An operand read from a variable needs that variable.
        int[] fromVariable = ints.clone();
        fromVariable[WiredEffectCineSpeech.OPERAND_OPTION] = 1;
        WiredSettings missingOperand = this.settings("", new int[0], fromVariable);
        missingOperand.setVariableIds(new String[] {"custom:21", "n"});
        assertEquals(WiredEffectCineSpeech.MISSING_VARIABLE, refusal(speech, missingOperand));

        // A unary operator has no operand.
        int[] unary = fromVariable.clone();
        unary[WiredEffectCineSpeech.OPERATOR] = WiredEffectChangeVariableValue.OP_ABS;
        WiredSettings abs = this.settings("", new int[0], unary);
        abs.setVariableIds(new String[] {"custom:21", "n"});
        save(speech, abs);
        assertEquals(0, speech.state().intParam(WiredEffectCineSpeech.OPERAND_OPTION));
    }

    @Test
    void conditionsAndTriggerKeepNoInts() throws Exception {
        WiredConditionCameraControlled condition = this.box(newControlled());
        WiredSettings settings = this.settings("", new int[] {1, 2}, 4, 5);
        settings.setQuantifierCode(1);
        assertTrue(condition.saveData(settings));
        assertEquals(1, condition.officialQuantifierCode());
        assertTrue(condition.state().picks().isEmpty());

        WiredTriggerSkipCamera trigger = this.box(newSkip());
        assertTrue(trigger.saveData(this.settings("", new int[0], 1, 2)));
        assertEquals(WiredTriggerType.CUSTOM, trigger.getType());
        assertTrue(trigger.isTriggeredByRoomUnit());
    }

    // ----- what they send -----

    @Test
    void controlCameraTakesTheViewersCameraWithItsParams() {
        WiredEffectCineControlCamera box = this.box(newControl());
        save(box, this.settings("", new int[0], 1, 1, 1, 300, 900, 1, 1, 1, 1, 1));
        box.execute(this.context());

        assertEquals(
                WiredCinematicOperation.control(new int[] {1, 1, 1, 300, 900, 1, 1, 1, 1, 1}),
                this.lastTo(this.viewer));
        assertTrue(WiredCinematic.isControlled(this.room, this.viewer));
        assertTrue(box.requiresTriggeringUser());
    }

    @Test
    void onlyPlayersInTheViewersSelectionGetOperations() {
        User other = this.player(2);
        RoomUnit bot = new RoomUnit();
        bot.setId(9);
        bot.setRoomUnitType(RoomUnitType.BOT);
        this.usersBySource.put(SELECTOR, List.of(other.getRoomUnit(), bot));
        WiredEffectCineControlCamera box = this.box(newControl());
        WiredSettings settings = this.settings("", new int[0]);
        settings.setUserSourceTypes(new int[] {SELECTOR});
        save(box, settings);
        box.execute(this.context());

        assertTrue(this.sentTo(this.viewer).isEmpty());
        assertEquals(1, this.sentTo(other).size());
        assertFalse(box.requiresTriggeringUser());
    }

    @Test
    void stopShakeZoomAndFxSendTheirOperation() {
        this.controlViewer();
        WiredEffectCineCameraShake shake = this.box(newShake());
        save(shake, this.settings("", new int[0], 1500, 12));
        shake.execute(this.context());
        assertEquals(WiredCinematicOperation.shake(1500, 12), this.lastTo(this.viewer));

        WiredEffectCineZoomCamera zoom = this.box(newZoom());
        save(zoom, this.settings("", new int[0], 400, 300));
        zoom.execute(this.context());
        assertEquals(WiredCinematicOperation.zoom(400, 300), this.lastTo(this.viewer));

        WiredEffectCineCameraFx fx = this.box(newFx());
        save(fx, this.settings("", new int[0], 2, 2000, 70, 1));
        fx.execute(this.context());
        assertEquals(WiredCinematicOperation.fx(2, 2000, 70, true), this.lastTo(this.viewer));

        WiredEffectCineStopCamera stop = this.box(newStop());
        save(stop, this.settings("", new int[0], 600, 1));
        stop.execute(this.context());
        assertEquals(WiredCinematicOperation.stop(600, true), this.lastTo(this.viewer));
        assertFalse(WiredCinematic.isControlled(this.room, this.viewer));

        // Without control the camera ops are skipped.
        int count = this.sentTo(this.viewer).size();
        shake.execute(this.context());
        zoom.execute(this.context());
        fx.execute(this.context());
        assertEquals(count, this.sentTo(this.viewer).size());
    }

    @Test
    void moveAndFollowTargetAFurniOrAUser() {
        this.controlViewer();
        UserItem chair = this.furni((short) 3, (short) 4, 0.5);
        WiredEffectCineMoveCamera move = this.box(newMove());
        save(move, this.settings("", new int[] {chair.getId()}, 1200, 3, 0));
        move.execute(this.context());
        assertEquals(
                new WiredCinematicOperation(72, new int[] {1200, 3, 3000, 4000, 500, 10, chair.getId()}, ""),
                this.lastTo(this.viewer));

        User target = this.player(2);
        this.usersBySource.put(SELECTOR, List.of(target.getRoomUnit()));
        WiredEffectCineFollowObject follow = this.box(newFollow());
        WiredSettings settings = this.settings("", new int[0], 1);
        settings.setUserSourceTypes(new int[] {WiredSourceUtil.SOURCE_TRIGGER, SELECTOR});
        save(follow, settings);
        follow.execute(this.context());
        assertEquals(new WiredCinematicOperation(73, new int[] {100, 2}, ""), this.lastTo(this.viewer));

        // Nothing to move to: nothing is sent.
        int count = this.sentTo(this.viewer).size();
        WiredEffectCineMoveCamera nowhere = this.box(newMove());
        save(nowhere, this.settings("", new int[0]));
        nowhere.execute(this.context());
        assertEquals(count, this.sentTo(this.viewer).size());
    }

    @Test
    void darknessSendsItsValuesOrItsVariables() {
        WiredEffectCineDarkness darkness = this.box(newDarkness());
        save(darkness, this.settings("", new int[0], 0, 0, 60, 0, 0, 4, 0, 2, 1, 1, 0));
        darkness.execute(this.context());
        assertEquals(WiredCinematicOperation.darkness(0, 60, 4, 2, 1, 1, null), this.lastTo(this.viewer), "no spot");

        UserItem lamp = this.furni((short) 1, (short) 2, 0);
        save(darkness, this.settings("", new int[] {lamp.getId()}, 0, 0, 60, 0, 0, 4, 0, 2, 1, 1, 0));
        darkness.execute(this.context());
        assertArrayEquals(
                new int[] {0, 60, 4, 2, 1, 1, 10, lamp.getId()},
                this.lastTo(this.viewer).params());

        save(darkness, this.settings("", new int[0], 1, 0, 60, 0, 0, 4, 0, 2, 1, 1, 0));
        darkness.execute(this.context());
        assertEquals(1, this.lastTo(this.viewer).params()[0], "off");

        // Amount and radius read from global variables, clamped to the ranges.
        this.define(30, true, false);
        this.define(31, true, false);
        when(this.roomVariables.getCurrentValue(30)).thenReturn(150);
        when(this.roomVariables.getCurrentValue(31)).thenReturn(7);
        int global = WiredValueVariable.TARGET_GLOBAL;
        WiredSettings variables = this.settings("", new int[0], 0, 1, 60, global, 1, 4, global, 2, 1, 1, 0);
        variables.setVariableIds(new String[] {"custom:30", "custom:31"});
        save(darkness, variables);
        darkness.execute(this.context());
        assertArrayEquals(
                new int[] {0, 100, 7, 2, 1, 1, 0, -1}, this.lastTo(this.viewer).params());

        // A variable without a definition: nothing is sent.
        this.definitions.remove(31);
        int count = this.sentTo(this.viewer).size();
        darkness.execute(this.context());
        assertEquals(count, this.sentTo(this.viewer).size());
    }

    @Test
    void speechOpensABubblePerSpeakerWithTheViewersName() {
        this.controlViewer();
        User speaker = this.player(3);
        this.usersBySource.put(SELECTOR, List.of(speaker.getRoomUnit()));
        WiredEffectCineSpeech speech = this.box(newSpeech());
        WiredSettings settings = this.settings("Hello %user%", new int[0], 1, 1, 5000, 1, 1, 2000, 0, 0, 0, 0, 1, 0);
        settings.setUserSourceTypes(new int[] {WiredSourceUtil.SOURCE_TRIGGER, SELECTOR});
        save(speech, settings);
        speech.execute(this.context());

        WiredCinematicOperation bubble = this.lastTo(this.viewer);
        assertEquals(80, bubble.code());
        int[] params = bubble.params();
        assertArrayEquals(new int[] {100, 3, 5000, 1, 2000}, java.util.Arrays.copyOf(params, 5));
        assertEquals(1, params[6], "right side");
        assertEquals("Hello player1", bubble.text());

        // Without auto close and next: 0 and -1.
        save(speech, this.settings("Furni says", new int[] {
            this.furni((short) 0, (short) 0, 0).getId()
        }));
        speech.execute(this.context());
        int[] furniBubble = this.lastTo(this.viewer).params();
        assertEquals(10, furniBubble[0]);
        assertEquals(0, furniBubble[2]);
        assertEquals(-1, furniBubble[4]);
    }

    @Test
    void aSpeechBubbleChangesTheViewersVariableWhenItEnds() {
        this.controlViewer();
        this.define(40, true, false);
        when(this.userVariables.getCurrentValue(1, 40)).thenReturn(5);
        WiredEffectCineSpeech speech = this.box(newSpeech());
        int[] ints = {
            0, 0, 4000, 0, 0, 1000, WiredEffectChangeVariableValue.OP_ADD, 0, 3, 0, 0, WiredCinematicSpeech.REASON_NEXT
        };
        WiredSettings settings = this.settings(
                "Hi", new int[] {this.furni((short) 0, (short) 0, 0).getId()}, ints);
        settings.setVariableIds(new String[] {"custom:40", "n"});
        save(speech, settings);
        speech.execute(this.context());

        int speechId = this.lastTo(this.viewer).params()[5];
        assertTrue(WiredCinematic.speechCompleted(this.room, this.viewer, ROOM_ID, speechId, 0));
        Mockito.verify(this.userVariables).updateVariableValue(1, 40, 8);
    }

    @Test
    void closeSpeechClosesTheSpeakersBubble() {
        this.controlViewer();
        UserItem sign = this.furni((short) 0, (short) 0, 0);
        WiredEffectCineSpeech speech = this.box(newSpeech());
        save(speech, this.settings("Hi", new int[] {sign.getId()}));
        speech.execute(this.context());
        assertEquals(1, WiredCinematic.openSpeeches(this.room, this.viewer));

        WiredEffectCineCloseSpeech close = this.box(newCloseSpeech());
        save(close, this.settings("", new int[] {sign.getId()}));
        close.execute(this.context());
        assertEquals(WiredCinematicOperation.closeSpeech(10, sign.getId()), this.lastTo(this.viewer));
        assertEquals(0, WiredCinematic.openSpeeches(this.room, this.viewer));
    }

    // ----- conditions and trigger -----

    @Test
    void theConditionsAskWhetherTheCameraIsControlled() throws Exception {
        WiredConditionCameraControlled controlled = this.box(newControlled());
        WiredConditionNoCameraControl notControlled = this.box(newNotControlled());
        assertTrue(controlled.saveData(this.settings("", new int[0])));
        assertTrue(notControlled.saveData(this.settings("", new int[0])));

        assertFalse(controlled.evaluate(this.context()));
        assertTrue(notControlled.evaluate(this.context()));
        this.controlViewer();
        assertTrue(controlled.evaluate(this.context()));
        assertFalse(notControlled.evaluate(this.context()));

        // No players selected (bots have no camera): both answer false.
        RoomUnit bot = new RoomUnit();
        bot.setRoomUnitType(RoomUnitType.BOT);
        this.usersBySource.put(WiredSourceUtil.SOURCE_TRIGGER, List.of(bot));
        assertFalse(controlled.evaluate(this.context()));
        assertFalse(notControlled.evaluate(this.context()));
    }

    @Test
    void theConditionQuantifierAsksAllOrAny() throws Exception {
        User other = this.player(2);
        this.usersBySource.put(WiredSourceUtil.SOURCE_TRIGGER, List.of(this.viewer.getRoomUnit(), other.getRoomUnit()));
        this.controlViewer();
        WiredConditionCameraControlled all = this.box(newControlled());
        assertTrue(all.saveData(this.settings("", new int[0])));
        assertFalse(all.evaluate(this.context()));

        WiredConditionCameraControlled any = this.box(newControlled());
        WiredSettings settings = this.settings("", new int[0]);
        settings.setQuantifierCode(1);
        assertTrue(any.saveData(settings));
        assertTrue(any.evaluate(this.context()));
    }

    @Test
    void theTriggerMatchesOnlyTheSkipEvent() {
        WiredTriggerSkipCamera trigger = this.box(newSkip());
        WiredEvent skip = WiredEvent.builder(WiredEvent.Type.CUSTOM, this.room)
                .actor(this.viewer.getRoomUnit())
                .text(WiredCinematic.SKIP_EVENT_TEXT)
                .build();
        WiredEvent other = WiredEvent.builder(WiredEvent.Type.CUSTOM, this.room)
                .actor(this.viewer.getRoomUnit())
                .text("something else")
                .build();
        assertTrue(trigger.matches(trigger, skip));
        assertFalse(trigger.matches(trigger, other));
        assertFalse(trigger.matches(trigger, null));
    }

    // ----- walk to furni -----

    @Test
    void walkToFurniMovesAPlayerWhoseCameraAControlBoxTook() {
        when(this.room.getLayout()).thenReturn(mock(RoomLayout.class));
        UserItem target = this.furni((short) 2, (short) 2, 0);
        WiredEffectUserWalkToFurni walk = this.box(new WiredEffectUserWalkToFurni(
                id(), 1, base("wf_act_user_walk_to_furni", WiredEffectUserWalkToFurni.class), "", 0, 0));
        WiredSettings settings = this.settings("", new int[] {target.getId()});
        settings.setFurniSourceTypes(new int[] {WiredSourceUtil.SOURCE_SELECTED});
        save(walk, settings);
        RoomTile tile = mock(RoomTile.class);
        RoomUnit unit = this.viewer.getRoomUnit();

        try (MockedStatic<WiredWalkTargets> targets = mockStatic(WiredWalkTargets.class)) {
            targets.when(() -> WiredWalkTargets.reachableTile(any(), any(), any()))
                    .thenReturn(tile);
            walk.execute(this.context());
            Mockito.verify(unit, Mockito.never()).setGoalLocation(tile);

            WiredEffectCineControlCamera control = this.box(newControl());
            save(control, this.settings("", new int[0]));
            control.execute(this.context());
            walk.execute(this.context());
            Mockito.verify(unit).setGoalLocation(tile);
        }
    }

    // ----- boxes -----

    private static WiredEffectCineControlCamera newControl() {
        return new WiredEffectCineControlCamera(
                id(), 1, base("wf_act_cine_control_camera", WiredEffectCineControlCamera.class), "", 0, 0);
    }

    private static WiredEffectCineStopCamera newStop() {
        return new WiredEffectCineStopCamera(
                id(), 1, base("wf_act_cine_stop_camera", WiredEffectCineStopCamera.class), "", 0, 0);
    }

    private static WiredEffectCineCameraShake newShake() {
        return new WiredEffectCineCameraShake(
                id(), 1, base("wf_act_cine_camera_shake", WiredEffectCineCameraShake.class), "", 0, 0);
    }

    private static WiredEffectCineMoveCamera newMove() {
        return new WiredEffectCineMoveCamera(
                id(), 1, base("wf_act_cine_move_camera", WiredEffectCineMoveCamera.class), "", 0, 0);
    }

    private static WiredEffectCineFollowObject newFollow() {
        return new WiredEffectCineFollowObject(
                id(), 1, base("wf_act_cine_follow_object", WiredEffectCineFollowObject.class), "", 0, 0);
    }

    private static WiredEffectCineZoomCamera newZoom() {
        return new WiredEffectCineZoomCamera(
                id(), 1, base("wf_act_cine_zoom_camera", WiredEffectCineZoomCamera.class), "", 0, 0);
    }

    private static WiredEffectCineCameraFx newFx() {
        return new WiredEffectCineCameraFx(
                id(), 1, base("wf_act_cine_camera_fx", WiredEffectCineCameraFx.class), "", 0, 0);
    }

    private static WiredEffectCineDarkness newDarkness() {
        return new WiredEffectCineDarkness(
                id(), 1, base("wf_act_cine_darkness", WiredEffectCineDarkness.class), "", 0, 0);
    }

    private static WiredEffectCineSpeech newSpeech() {
        return new WiredEffectCineSpeech(id(), 1, base("wf_act_cine_speech", WiredEffectCineSpeech.class), "", 0, 0);
    }

    private static WiredEffectCineCloseSpeech newCloseSpeech() {
        return new WiredEffectCineCloseSpeech(
                id(), 1, base("wf_act_cine_close_speech", WiredEffectCineCloseSpeech.class), "", 0, 0);
    }

    private static WiredConditionCameraControlled newControlled() {
        return new WiredConditionCameraControlled(
                id(), 1, base("wf_cnd_cine_camera_controlled", WiredConditionCameraControlled.class), "", 0, 0);
    }

    private static WiredConditionNoCameraControl newNotControlled() {
        return new WiredConditionNoCameraControl(
                id(), 1, base("wf_cnd_cine_no_camera_control", WiredConditionNoCameraControl.class), "", 0, 0);
    }

    private static WiredTriggerSkipCamera newSkip() {
        return new WiredTriggerSkipCamera(
                id(), 1, base("wf_trg_cine_skip_camera", WiredTriggerSkipCamera.class), "", 0, 0);
    }
}
