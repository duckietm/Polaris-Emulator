package polaris.messages.incoming.rooms.competition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.competition.RoomCompetition;
import polaris.hotel.rooms.competition.RoomCompetitionManager;
import polaris.hotel.rooms.competition.RoomCompetitionResult;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.MessageComposer;

class RoomCompetitionVotingTest {
    private static final int NOW = 250;
    private static final int VISITOR = 7;
    private static final int ENTRY = 11;

    private final RoomCompetition competition =
            new RoomCompetition(1, "spring", "Spring", List.of(), 3, 100, 200, 200, 300, 0);
    private final RoomCompetitionManager manager = mock(RoomCompetitionManager.class);
    private final GameClient client = mock(GameClient.class);
    private final ClientMessage packet = mock(ClientMessage.class);

    @BeforeEach
    void aVisitorInARoomThatTakesPart() {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        Room room = mock(Room.class);
        when(client.getUser()).thenReturn(user);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(VISITOR);
        when(info.getCurrentRoom()).thenReturn(room);
        when(room.getOwnerId()).thenReturn(8);
        when(room.getId()).thenReturn(5);
        when(packet.readString()).thenReturn("spring");
        when(manager.active()).thenReturn(competition);
        when(manager.entryId(5, competition)).thenReturn(ENTRY);
        when(manager.votesLeft(VISITOR, competition)).thenReturn(2);
    }

    private void handle(MessageHandler handler) throws Exception {
        handler.client = client;
        handler.packet = packet;
        try (MockedStatic<RoomCompetitionManager> managers = mockStatic(RoomCompetitionManager.class);
                MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            managers.when(RoomCompetitionManager::getInstance).thenReturn(manager);
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(NOW);
            handler.handle();
        }
    }

    /** The result code and the votes left of the one answer. */
    private List<Integer> answer() {
        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client).sendResponse(sent.capture());
        ByteBuf body = sent.getValue().compose().get();
        body.skipBytes(6);
        body.readInt();
        body.skipBytes("spring".getBytes(StandardCharsets.UTF_8).length + 2);
        return List.of(body.readInt(), body.readInt());
    }

    @Test
    void aRoomNotVotedForOffersTheVote() throws Exception {
        handle(new RoomCompetitionInitEvent());

        assertEquals(List.of(RoomCompetitionResult.VOTE_ALLOWED, 2), answer());
    }

    @Test
    void aRoomVotedForBeforeShowsNothingOnEntry() throws Exception {
        when(manager.hasVoted(VISITOR, ENTRY, competition)).thenReturn(true);

        handle(new RoomCompetitionInitEvent());

        verify(client, never()).sendResponse(any(MessageComposer.class));
    }

    @Test
    void castingTheVoteTakesTheButtonAwayAndKeepsTheVotesForOtherRooms() throws Exception {
        when(manager.hasVoted(anyInt(), anyInt(), any())).thenReturn(true);

        handle(new VoteForRoomEvent());

        verify(manager).vote(VISITOR, ENTRY, competition);
        assertEquals(List.of(RoomCompetitionResult.VOTE_ALREADY_CAST, 2), answer());
    }
}
