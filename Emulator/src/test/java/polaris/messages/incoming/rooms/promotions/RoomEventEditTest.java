package polaris.messages.incoming.rooms.promotions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomPromotion;
import polaris.hotel.rooms.RoomPromotionManager;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.navigator.CanCreateEventComposer;
import polaris.messages.outgoing.rooms.promotions.RoomAdErrorComposer;
import polaris.messages.outgoing.rooms.promotions.RoomEventCancelComposer;

/** Rights holders edit and end the room's event too, a filtered text is reported, and a late "End event" is answered. */
class RoomEventEditTest {
    private final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
    private final GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
    private final Room room = mock(Room.class);
    private final RoomPromotionManager promotions = mock(RoomPromotionManager.class);
    private final RoomPromotion promotion = mock(RoomPromotion.class);

    @BeforeEach
    void setUp() {
        when(this.room.getId()).thenReturn(7);
        when(this.room.getOwnerId()).thenReturn(1);
        when(this.room.getPromotion()).thenReturn(this.promotion);
        when(this.room.getPromotionManager()).thenReturn(this.promotions);
        when(this.room.getOwnerName()).thenReturn("owner");
        when(this.promotion.getTitle()).thenReturn("Party");
        when(this.promotion.getDescription()).thenReturn("Dance");
        when(this.client.getUser().getUserInfo().getId()).thenReturn(2);
        when(this.client.getUser().getUserInfo().getCurrentRoom()).thenReturn(this.room);
        when(this.environment.getRoomManager().getRoom(7)).thenReturn(this.room);
        when(this.environment.getWordFilter().filter(anyString(), any()))
                .thenAnswer(call -> call.<String>getArgument(0).replace("bad", "bobba"));
    }

    @Test
    void aRightsHolderEditsAndAVisitorDoesNot() throws Exception {
        this.handle(new UpdateRoomPromotionEvent(), "Disco", "");
        verify(this.promotion, never()).save();
        verify(this.client).sendResponse(isA(CanCreateEventComposer.class));

        when(this.room.hasModerationRights(any())).thenReturn(true);
        this.handle(new UpdateRoomPromotionEvent(), "Disco", "");
        verify(this.promotion).setTitle("Disco");
        verify(this.promotion).setDescription("");
        verify(this.promotion).save();
        verify(this.client, never()).sendResponse(isA(RoomAdErrorComposer.class));
    }

    @Test
    void aFilteredFieldIsReportedWithTheTextItGot() throws Exception {
        when(this.room.hasModerationRights(any())).thenReturn(true);
        this.handle(new UpdateRoomPromotionEvent(), "bad party", "clean");

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.client, atLeast(1)).sendResponse(sent.capture());
        List<RoomAdErrorComposer> notices = sent.getAllValues().stream()
                .filter(RoomAdErrorComposer.class::isInstance)
                .map(RoomAdErrorComposer.class::cast)
                .toList();
        assertEquals(1, notices.size());
        assertEquals(RoomEventText.ERROR_NAME_FILTERED, notices.getFirst().getErrorCode());
        assertEquals("bobba party", notices.getFirst().getUnknownString());
        verify(this.promotion).setTitle("bobba party");
    }

    @Test
    void theOfficialLimitsLeaveAnUnchangedLongerTitleWhole() {
        String old = "An older event with a much longer title";
        assertEquals(25, RoomEventText.name(old).length());
        assertEquals(100, RoomEventText.description("x".repeat(140)).length());
        assertEquals(old, RoomEventText.kept(old, old, RoomEventText.name(old)));
        assertEquals("New", RoomEventText.kept("New", old, RoomEventText.name("New")));
    }

    @Test
    void aRightsHolderEndsTheEventAndALateEndIsAnswered() throws Exception {
        when(this.promotions.endPromotion(anyInt())).thenReturn(true, false);

        this.handle(new CancelRoomPromotionEvent());
        verify(this.promotions, never()).endPromotion(anyInt());

        when(this.room.hasModerationRights(any())).thenReturn(true);
        this.handle(new CancelRoomPromotionEvent());
        verify(this.room).sendComposer(any(ServerMessage.class));
        verify(this.client, never()).sendResponse(isA(RoomEventCancelComposer.class));

        this.handle(new CancelRoomPromotionEvent());
        verify(this.client).sendResponse(isA(RoomEventCancelComposer.class));
    }

    private void handle(MessageHandler handler, String... texts) throws Exception {
        ClientMessage packet = mock(ClientMessage.class);
        when(packet.readInt()).thenReturn(7);
        if (texts.length == 2) when(packet.readString()).thenReturn(texts[0], texts[1]);
        handler.client = this.client;
        handler.packet = packet;

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(this.environment);
            handler.handle();
        }
    }
}
