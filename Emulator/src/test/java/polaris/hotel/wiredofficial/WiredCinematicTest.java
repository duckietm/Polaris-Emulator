package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.items.interactions.wired.effects.WiredEffectChangeVariableValue;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserStats;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.rooms.items.TriggerColorWheelEvent;
import polaris.messages.incoming.wiredofficial.CinematicSpeechCompletedEvent;
import polaris.messages.incoming.wiredofficial.SkipCameraControlEvent;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.wiredofficial.CinematicOperationsComposer;

/** The wired cinematic camera: control and its restrictions, operations, speech bookkeeping, skip and cleanup. */
class WiredCinematicTest {
    private static final int ROOM_ID = 4_242;
    private static final int VARIABLE = 600;
    private static final int ADD = WiredEffectChangeVariableValue.OP_ADD;

    private ContextMenuRoom world;
    private User viewer;
    private User other;
    private List<MessageComposer> sent;
    private List<MessageComposer> sentToOther;
    private MockedStatic<WiredManager> manager;
    private final List<WiredEvent> raised = new ArrayList<>();

    @BeforeEach
    void setUp() {
        this.world = new ContextMenuRoom();
        when(this.world.room.getId()).thenReturn(ROOM_ID);
        this.viewer = this.world.user(1);
        this.other = this.world.user(2);
        this.sent = ContextMenuRoom.sent(this.viewer);
        this.sentToOther = ContextMenuRoom.sent(this.other);
        when(this.world.room.getUsers()).thenReturn(List.of(this.viewer, this.other));
        when(this.world.room.hasRights(this.other)).thenReturn(true);
        when(this.world.userVariables.updateVariableValue(anyInt(), anyInt(), any()))
                .thenAnswer(call -> {
                    this.world
                            .userValues
                            .computeIfAbsent(call.<Integer>getArgument(0), _ -> new java.util.HashMap<>())
                            .put(call.getArgument(1), call.<Integer>getArgument(2));
                    return true;
                });
        this.world.userValue(this.viewer, VARIABLE, 10);
        this.manager = mockStatic(WiredManager.class);
        this.manager
                .when(() -> WiredManager.handleEvent(any(WiredEvent.class)))
                .thenAnswer(call -> this.raised.add(call.getArgument(0)));
        WiredRuntimeErrors.clear(this.world.room);
    }

    @AfterEach
    void tearDown() {
        this.manager.close();
        WiredRuntimeErrors.clear(this.world.room);
        WiredCinematic.clear();
    }

    // ----- helpers -----

    private static int[] control(int walk, int chat, int interact, int skip, int bubbles) {
        int[] params = {walk, chat, 0, 200, 800, interact, skip, bubbles, 0, 0};
        return params;
    }

    /** The operations of every 848 the user was sent, in order. */
    private List<WiredCinematicOperation> operations(List<MessageComposer> composers) {
        List<WiredCinematicOperation> operations = new ArrayList<>();
        for (MessageComposer composer : composers) {
            if (!(composer instanceof CinematicOperationsComposer)) continue;
            ClientMessage body = ContextMenuRoom.read(composer);
            try {
                assertEquals(Outgoing.CinematicOperationsComposer, body.getMessageId());
                assertEquals(ROOM_ID, body.readInt());
                for (int count = body.readInt(); count > 0; count--) {
                    int code = body.readInt();
                    int[] params = new int[body.readInt()];
                    for (int i = 0; i < params.length; i++) params[i] = body.readInt();
                    String text = code == WiredCinematicOperation.SPEECH ? body.readString() : "";
                    operations.add(new WiredCinematicOperation(code, params, text));
                }
                assertEquals(0, body.bytesAvailable());
            } finally {
                body.release();
            }
        }
        return operations;
    }

    private WiredCinematicOperation last() {
        List<WiredCinematicOperation> operations = this.operations(this.sent);
        return operations.getLast();
    }

    private long errors(List<MessageComposer> composers) {
        return composers.stream().filter(BubbleAlertComposer.class::isInstance).count();
    }

    private static WiredCinematic.Speech speech(int reasonMask, int operator, Integer operand) {
        return new WiredCinematic.Speech(
                4000, true, 1000, false, "Hello", reasonMask, operator, () -> operand, VARIABLE);
    }

    /** The client's report once every timer of {@link #speech} ran out. */
    private boolean completed(Room room, User user, int roomId, int speechId, int result) {
        return WiredCinematic.speechCompleted(
                room, user, roomId, speechId, result, System.nanoTime() / 1_000_000L + 4000);
    }

    private static WiredCinematicTarget speaker(int unitId) {
        return WiredCinematicTarget.speaker(WiredCinematicOperation.CATEGORY_UNIT, unitId);
    }

    /** Opens one bubble of the speaker for the viewer and gives back its speech id. */
    private int speak(int speakerId, WiredCinematic.Speech speech) {
        assertEquals(1, WiredCinematic.speak(this.world.room, this.viewer, List.of(speaker(speakerId)), speech));
        return this.last().params()[5];
    }

    private int value() {
        return this.world.userValues.get(1).get(VARIABLE);
    }

    private void handle(MessageHandler handler, io.netty.buffer.ByteBuf body) throws Exception {
        handler.client = this.viewer.getClient();
        handler.packet = new ClientMessage(0, body);
        handler.handle();
    }

    // ----- composer -----

    @Test
    void theComposerWritesEachOperationAndTheTextOnlyForSpeech() {
        WiredCinematicOperation speech = WiredCinematicOperation.speech(speaker(9), 0, false, -1, 3, true, "Hi");
        ClientMessage body = ContextMenuRoom.read(
                new CinematicOperationsComposer(ROOM_ID, List.of(WiredCinematicOperation.zoom(800, 150), speech)));
        try {
            assertEquals(848, body.getMessageId());
            assertEquals(ROOM_ID, body.readInt());
            assertEquals(2, body.readInt());
            assertEquals(74, body.readInt());
            assertEquals(2, body.readInt());
            assertEquals(800, body.readInt());
            assertEquals(150, body.readInt());
            assertEquals(80, body.readInt());
            assertEquals(7, body.readInt());
            int[] params = new int[7];
            for (int i = 0; i < 7; i++) params[i] = body.readInt();
            assertArrayEquals(new int[] {100, 9, 0, 0, -1, 3, 1}, params);
            assertEquals("Hi", body.readString());
            assertEquals(0, body.bytesAvailable());
        } finally {
            body.release();
        }
    }

    @Test
    void operationsEncodeTheirParams() {
        WiredCinematicTarget furni = new WiredCinematicTarget(10, 55, 3000, 4000, 1500);
        assertArrayEquals(
                new int[] {800, 1}, WiredCinematicOperation.stop(800, true).params());
        assertArrayEquals(
                new int[] {1000, 8}, WiredCinematicOperation.shake(1000, 8).params());
        assertArrayEquals(
                new int[] {800, 2, 3000, 4000, 1500, 10, 55},
                WiredCinematicOperation.move(800, 2, furni).params());
        assertArrayEquals(
                new int[] {10, 55}, WiredCinematicOperation.follow(furni).params());
        assertArrayEquals(
                new int[] {3, 1000, 50, 1},
                WiredCinematicOperation.fx(3, 1000, 50, true).params());
        assertArrayEquals(
                new int[] {0, 80, 3, 1, 2, 1, 0, -1},
                WiredCinematicOperation.darkness(0, 80, 3, 1, 2, 1, null).params());
        assertArrayEquals(
                new int[] {0, 80, 3, 1, 2, 1, 10, 55},
                WiredCinematicOperation.darkness(0, 80, 3, 1, 2, 1, furni).params());
        assertArrayEquals(
                new int[] {20, 7}, WiredCinematicOperation.closeSpeech(20, 7).params());
        assertEquals(10, WiredCinematicOperation.control(new int[] {1, 1}).params().length);
        assertEquals("", WiredCinematicOperation.zoom(1, 2).text());
    }

    @Test
    void furniAndUnitTargetsCarryTheirCategoryAndPosition() {
        UserItem floor = this.world.floor(31);
        when(floor.getX()).thenReturn((short) 3);
        when(floor.getY()).thenReturn((short) 4);
        when(floor.getZ()).thenReturn(1.25);
        UserItem wall = this.world.wall(32);
        RoomUnit unit = this.viewer.getRoomUnit();

        WiredCinematicTarget floorTarget = WiredCinematicTarget.of(floor);
        assertEquals(new WiredCinematicTarget(10, 31, 3000, 4000, 1250), floorTarget);
        assertEquals(20, WiredCinematicTarget.of(wall).category());
        assertEquals(100, WiredCinematicTarget.of(unit).category());
        assertEquals(1, WiredCinematicTarget.of(unit).id());
    }

    // ----- control and restrictions -----

    @Test
    void controlSetsTheUnitFlagAndSendsOp76ToTheViewerOnly() {
        int[] params = control(0, 0, 0, 0, 0);
        WiredCinematic.control(this.world.room, this.viewer, params);

        assertTrue(WiredCinematic.isControlled(this.world.room, this.viewer));
        assertFalse(WiredCinematic.isControlled(this.world.room, this.other));
        assertEquals(true, this.viewer.getRoomUnit().getCacheable().get(WiredCinematic.CAMERA_CONTROLLED_KEY));
        assertEquals(WiredCinematicOperation.control(params), this.last());
        assertTrue(this.operations(this.sentToOther).isEmpty());
    }

    @Test
    void theControlRefusesWalkingChatAndFurniUnlessItAllowsThem() {
        Room room = this.world.room;
        assertFalse(WiredCinematic.walkBlocked(room, this.viewer));
        assertFalse(WiredCinematic.chatBlocked(room, this.viewer));
        assertFalse(WiredCinematic.interactionBlocked(room, this.viewer));

        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        assertTrue(WiredCinematic.walkBlocked(room, this.viewer));
        assertTrue(WiredCinematic.chatBlocked(room, this.viewer));
        assertTrue(WiredCinematic.interactionBlocked(room, this.viewer));

        // The chat bar stays only with "keep the speech bubbles" (7) and "keep the chat bar" (1).
        WiredCinematic.control(room, this.viewer, control(1, 0, 1, 0, 1));
        assertFalse(WiredCinematic.walkBlocked(room, this.viewer));
        assertTrue(WiredCinematic.chatBlocked(room, this.viewer));
        assertFalse(WiredCinematic.interactionBlocked(room, this.viewer));
        WiredCinematic.control(room, this.viewer, control(1, 1, 1, 0, 0));
        assertTrue(WiredCinematic.chatBlocked(room, this.viewer));
        WiredCinematic.control(room, this.viewer, control(1, 1, 1, 0, 1));
        assertFalse(WiredCinematic.chatBlocked(room, this.viewer));

        WiredCinematic.stop(room, this.viewer, 800, false);
        assertFalse(WiredCinematic.walkBlocked(room, this.viewer));
        assertFalse(WiredCinematic.chatBlocked(room, this.viewer));
        assertFalse(WiredCinematic.interactionBlocked(room, this.viewer));
        assertNull(this.viewer.getRoomUnit().getCacheable().get(WiredCinematic.CAMERA_CONTROLLED_KEY));
    }

    @Test
    void furniHandlersIgnoreAPlayerWhoseControlRefusesInteraction() throws Exception {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(1, 1, 0, 0, 1));
        this.handle(new TriggerColorWheelEvent(), Unpooled.buffer().writeInt(77));
        verify(room, never()).getUserItem(77);

        WiredCinematic.control(room, this.viewer, control(1, 1, 1, 0, 1));
        this.handle(new TriggerColorWheelEvent(), Unpooled.buffer().writeInt(77));
        verify(room).getUserItem(77);
    }

    @Test
    void stopIsSentAlsoWithoutControl() {
        WiredCinematic.stop(this.world.room, this.viewer, 500, true);
        assertEquals(WiredCinematicOperation.stop(500, true), this.last());
        assertFalse(WiredCinematic.isControlled(this.world.room, this.viewer));
    }

    @Test
    void controlledOperationsAreSkippedAndReportedWithoutControl() {
        Room room = this.world.room;
        assertFalse(WiredCinematic.sendControlled(room, this.viewer, WiredCinematicOperation.shake(1000, 8)));
        assertTrue(this.operations(this.sent).isEmpty());
        assertEquals(1, this.errors(this.sentToOther), "the builder gets camera_not_controlled");
        assertEquals(0, this.errors(this.sent), "players without rights do not");

        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        assertTrue(WiredCinematic.sendControlled(room, this.viewer, WiredCinematicOperation.shake(1000, 8)));
        assertEquals(WiredCinematicOperation.shake(1000, 8), this.last());
    }

    @Test
    void dizzinessFlashAndBlurNeedTheControlButOtherEffectsDoNot() {
        Room room = this.world.room;
        for (int type : new int[] {2, 3, 9}) {
            assertFalse(WiredCinematic.fx(room, this.viewer, type, 1000, 50, false), "fx " + type);
        }
        assertTrue(WiredCinematic.fx(room, this.viewer, 1, 0, 50, false));
        assertEquals(WiredCinematicOperation.fx(1, 0, 50, false), this.last());

        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        assertTrue(WiredCinematic.fx(room, this.viewer, 2, 1000, 50, true));
        assertEquals(WiredCinematicOperation.fx(2, 1000, 50, true), this.last());
    }

    @Test
    void darknessNeedsNoControl() {
        WiredCinematicOperation on = WiredCinematicOperation.darkness(0, 80, 3, 0, 1, 0, null);
        WiredCinematic.darkness(this.world.room, this.viewer, on);
        assertEquals(on, this.last());
    }

    // ----- speech -----

    @Test
    void speechNeedsTheControlAndCarriesItsBubble() {
        Room room = this.world.room;
        WiredCinematic.Speech speech = speech(0, 0, 1);
        assertEquals(0, WiredCinematic.speak(room, this.viewer, List.of(speaker(5)), speech));
        assertTrue(this.operations(this.sent).isEmpty());

        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int id = this.speak(5, speech);
        WiredCinematicOperation op = this.last();
        assertEquals(80, op.code());
        assertArrayEquals(new int[] {100, 5, 4000, 1, 1000, id, 0}, op.params());
        assertEquals("Hello", op.text());
        assertEquals(1, WiredCinematic.openSpeeches(room, this.viewer));
    }

    @Test
    void severalSpeakersGoInOnePacket() {
        WiredCinematic.control(this.world.room, this.viewer, control(0, 0, 0, 0, 0));
        int before = this.sent.size();
        assertEquals(
                2,
                WiredCinematic.speak(this.world.room, this.viewer, List.of(speaker(5), speaker(6)), speech(0, 0, 1)));
        assertEquals(before + 1, this.sent.size());
        assertEquals(2, WiredCinematic.openSpeeches(this.world.room, this.viewer));
    }

    @Test
    void theClientEndsABubbleByNextTimeoutOrCancel() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int add = WiredEffectChangeVariableValue.OP_ADD;

        int next = this.speak(5, speech(WiredCinematicSpeech.REASON_NEXT, add, 1));
        assertTrue(this.completed(room, this.viewer, ROOM_ID, next, 0));
        assertEquals(11, this.value());

        int timeout = this.speak(5, speech(WiredCinematicSpeech.REASON_TIMEOUT, add, 2));
        assertTrue(this.completed(room, this.viewer, ROOM_ID, timeout, 1));
        assertEquals(13, this.value());

        int cancel = this.speak(5, speech(WiredCinematicSpeech.REASON_SPEAKER_LEFT, add, 4));
        assertTrue(this.completed(room, this.viewer, ROOM_ID, cancel, 2));
        assertEquals(17, this.value());

        // A reason outside the mask ends the bubble without touching the variable.
        int outside = this.speak(5, speech(WiredCinematicSpeech.REASON_NEXT, add, 100));
        assertTrue(this.completed(room, this.viewer, ROOM_ID, outside, 1));
        assertEquals(17, this.value());
        assertEquals(0, WiredCinematic.openSpeeches(room, this.viewer));
    }

    @Test
    void unknownRepeatedForeignOrMalformedCompletionsAreIgnored() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int id = this.speak(5, speech(WiredCinematicSpeech.ALL_REASONS, ADD, 1));

        assertFalse(this.completed(room, this.viewer, ROOM_ID + 1, id, 0), "another room");
        assertFalse(this.completed(room, this.viewer, ROOM_ID, id, 7), "unknown result");
        assertFalse(this.completed(room, this.viewer, ROOM_ID, id + 1000, 0), "unknown id");
        assertFalse(this.completed(room, this.other, ROOM_ID, id, 0), "another player's bubble");
        assertTrue(this.completed(room, this.viewer, ROOM_ID, id, 0));
        assertFalse(this.completed(room, this.viewer, ROOM_ID, id, 0), "a repeat");
        assertEquals(11, this.value());
    }

    @Test
    void aNewBubbleOfTheSameSpeakerReplacesTheOpenOne() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int first = this.speak(5, speech(WiredCinematicSpeech.REASON_REPLACED, ADD, 5));
        this.speak(5, speech(0, 0, 1));

        assertEquals(15, this.value());
        assertEquals(1, WiredCinematic.openSpeeches(room, this.viewer));
        assertFalse(this.completed(room, this.viewer, ROOM_ID, first, 0), "already ended");
    }

    @Test
    void closeSpeechEndsTheSpeakersBubblesAsClosed() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        this.speak(5, speech(WiredCinematicSpeech.REASON_CLOSED, ADD, 3));
        this.speak(6, speech(WiredCinematicSpeech.REASON_CLOSED, ADD, 100));

        assertTrue(WiredCinematic.closeSpeech(room, this.viewer, List.of(speaker(5))));
        assertEquals(WiredCinematicOperation.closeSpeech(100, 5), this.last());
        assertEquals(13, this.value());
        assertEquals(1, WiredCinematic.openSpeeches(room, this.viewer));
    }

    @Test
    void closeSpeechNeedsTheControl() {
        assertFalse(WiredCinematic.closeSpeech(this.world.room, this.viewer, List.of(speaker(5))));
        assertTrue(this.operations(this.sent).isEmpty());
    }

    @Test
    void stopEndsEveryBubbleAsClosed() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        this.speak(5, speech(WiredCinematicSpeech.REASON_CLOSED, ADD, 3));
        this.speak(6, speech(WiredCinematicSpeech.REASON_NEXT, ADD, 100));

        WiredCinematic.stop(room, this.viewer, 800, false);
        assertEquals(13, this.value());
        assertEquals(0, WiredCinematic.openSpeeches(room, this.viewer));
    }

    @Test
    void theSpeakerLeavingEndsTheBubblesInOtherViews() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int otherUnit = this.other.getRoomUnit().getId();
        this.speak(otherUnit, speech(WiredCinematicSpeech.REASON_SPEAKER_LEFT, ADD, 7));

        WiredCinematic.userLeft(room, this.other);
        assertEquals(17, this.value());
        assertEquals(0, WiredCinematic.openSpeeches(room, this.viewer));
    }

    @Test
    void theOperationOfABubbleUsesTheVariableOperators() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int set = WiredEffectChangeVariableValue.OP_ASSIGN;

        int id = this.speak(5, speech(WiredCinematicSpeech.REASON_NEXT, set, -3));
        this.completed(room, this.viewer, ROOM_ID, id, 0);
        assertEquals(WiredVariableOperations.applyNormalized(set, 10, -3), this.value(), "same as the box");

        // A binary operator without an operand (its variable had no value) changes nothing.
        int missing = this.speak(5, speech(WiredCinematicSpeech.REASON_NEXT, ADD, null));
        this.completed(room, this.viewer, ROOM_ID, missing, 0);
        assertEquals(-3, this.value());

        // A unary operator needs none.
        int abs = this.speak(5, speech(WiredCinematicSpeech.REASON_NEXT, WiredEffectChangeVariableValue.OP_ABS, null));
        this.completed(room, this.viewer, ROOM_ID, abs, 0);
        assertEquals(3, this.value());
    }

    @Test
    void readOnlyOrValuelessVariablesAreNotChanged() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        this.world.define(VARIABLE, false, false);
        int id = this.speak(5, speech(WiredCinematicSpeech.REASON_NEXT, ADD, 1));
        this.completed(room, this.viewer, ROOM_ID, id, 0);
        verify(this.world.userVariables, never()).updateVariableValue(anyInt(), anyInt(), any());
    }

    @Test
    void openBubblesStopAtTwenty() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        List<WiredCinematicTarget> speakers = new ArrayList<>();
        for (int i = 0; i < 25; i++) speakers.add(speaker(100 + i));

        assertEquals(20, WiredCinematic.speak(room, this.viewer, speakers, speech(0, 0, 1)));
        assertEquals(20, WiredCinematic.openSpeeches(room, this.viewer));
        assertEquals(1, this.errors(this.sentToOther), "cinematic_speech_limit");
        // A speaker who already has a bubble may still replace it.
        assertEquals(1, WiredCinematic.speak(room, this.viewer, List.of(speaker(100)), speech(0, 0, 1)));
    }

    // ----- skip -----

    @Test
    void aSkipAllowedByTheControlReleasesTheCameraThenFiresTheTrigger() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 1, 0));

        assertTrue(WiredCinematic.skip(room, this.viewer));
        assertEquals(WiredCinematicOperation.stop(800, false), this.last());
        assertFalse(WiredCinematic.isControlled(room, this.viewer));
        assertEquals(1, this.raised.size());
        WiredEvent event = this.raised.getFirst();
        assertTrue(WiredCinematic.isSkipEvent(event));
        assertSame(this.viewer.getRoomUnit(), event.getActor().orElseThrow());
        assertFalse(WiredCinematic.skip(room, this.viewer), "nothing left to skip");
    }

    @Test
    void aSkipIsRefusedWithoutControlOrPermission() {
        Room room = this.world.room;
        assertFalse(WiredCinematic.skip(room, this.viewer), "not controlled");

        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        assertFalse(WiredCinematic.skip(room, this.viewer), "the control does not allow skipping");
        assertTrue(WiredCinematic.isControlled(room, this.viewer));
        assertTrue(this.raised.isEmpty());

        // A player who may change the room's wired may skip, but not in playtest.
        when(room.canModifyWired(this.viewer)).thenReturn(true);
        UserStats stats = mock(UserStats.class);
        when(stats.isPlayTestMode()).thenReturn(true);
        when(this.viewer.getUserStats()).thenReturn(stats);
        assertFalse(WiredCinematic.skip(room, this.viewer));
        when(stats.isPlayTestMode()).thenReturn(false);
        assertTrue(WiredCinematic.skip(room, this.viewer));
        assertEquals(1, this.raised.size());
    }

    @Test
    void theSkipHandlerGoesThroughTheRules() throws Exception {
        WiredCinematic.control(this.world.room, this.viewer, control(0, 0, 0, 1, 0));
        this.handle(new SkipCameraControlEvent(), Unpooled.buffer());
        assertFalse(WiredCinematic.isControlled(this.world.room, this.viewer));
        assertEquals(1, this.raised.size());
        assertEquals(500, new SkipCameraControlEvent().getRatelimit());
    }

    @Test
    void theSpeechCompletedHandlerReadsRoomSpeechAndResult() throws Exception {
        WiredCinematic.control(this.world.room, this.viewer, control(0, 0, 0, 0, 0));
        int id = this.speak(5, speech(WiredCinematicSpeech.REASON_SPEAKER_LEFT, ADD, 4));
        this.handle(
                new CinematicSpeechCompletedEvent(),
                Unpooled.buffer().writeInt(ROOM_ID).writeInt(id).writeInt(2));
        assertEquals(14, this.value());
        assertEquals(0, WiredCinematic.openSpeeches(this.world.room, this.viewer));
    }

    // ----- cleanup -----

    @Test
    void leavingDropsThePlayersStateAndFlag() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        this.speak(5, speech(0, 0, 1));

        WiredCinematic.userLeft(room, this.viewer);
        assertFalse(WiredCinematic.isControlled(room, this.viewer));
        assertFalse(WiredCinematic.walkBlocked(room, this.viewer));
        assertEquals(0, WiredCinematic.openSpeeches(room, this.viewer));
        assertNull(this.viewer.getRoomUnit().getCacheable().get(WiredCinematic.CAMERA_CONTROLLED_KEY));
    }

    @Test
    void unloadingTheRoomDropsEveryPlayer() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        WiredCinematic.control(room, this.other, control(0, 0, 0, 0, 0));

        WiredCinematic.drop(room);
        assertFalse(WiredCinematic.isControlled(room, this.viewer));
        assertFalse(WiredCinematic.isControlled(room, this.other));
    }

    @Test
    void theStateIsKeptPerRoom() {
        Room elsewhere = mock(Room.class);
        when(elsewhere.getId()).thenReturn(ROOM_ID + 1);
        WiredCinematic.control(this.world.room, this.viewer, control(0, 0, 0, 0, 0));
        assertFalse(WiredCinematic.isControlled(elsewhere, this.viewer));
        assertFalse(WiredCinematic.walkBlocked(elsewhere, this.viewer));
    }

    @Test
    void stopWithEffectsForgetsAnIdleViewer() {
        Room room = this.world.room;
        WiredCinematic.fx(room, this.viewer, 1, 0, 50, false);
        WiredCinematic.stop(room, this.viewer, 800, true);
        verify(this.world.userVariables, times(0)).updateVariableValue(anyInt(), anyInt(), any());
        assertEquals(0, WiredCinematic.openSpeeches(room, this.viewer));
    }

    @Test
    void aCompletionBeforeItsTimeIsIgnored() {
        Room room = this.world.room;
        WiredCinematic.control(room, this.viewer, control(0, 0, 0, 0, 0));
        int id = this.speak(5, speech(WiredCinematicSpeech.ALL_REASONS, ADD, 1));
        assertFalse(WiredCinematic.speechCompleted(room, this.viewer, ROOM_ID, id, 0), "next is not shown yet");
        assertFalse(WiredCinematic.speechCompleted(room, this.viewer, ROOM_ID, id, 1), "still open");
        assertEquals(1, WiredCinematic.openSpeeches(room, this.viewer));
        assertTrue(this.completed(room, this.viewer, ROOM_ID, id, 1));
        assertEquals(11, this.value());
    }
}
