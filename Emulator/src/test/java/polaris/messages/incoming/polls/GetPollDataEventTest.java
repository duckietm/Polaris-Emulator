package polaris.messages.incoming.polls;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.polls.Poll;
import polaris.hotel.rooms.Room;
import polaris.messages.ClientMessage;
import polaris.messages.outgoing.polls.PollErrorComposer;
import polaris.messages.outgoing.polls.PollQuestionsComposer;

/** Opening an offer whose poll is gone used to be answered with silence; the client now closes it with a message. */
class GetPollDataEventTest {
    private final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
    private final GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
    private final Room room = mock(Room.class);

    @Test
    void aPollOfAnotherRoomOrARemovedPollIsAnError() throws Exception {
        when(this.room.getPollId()).thenReturn(9);
        this.ask(5);
        verify(this.client).sendResponse(isA(PollErrorComposer.class));

        when(this.room.getPollId()).thenReturn(5);
        when(this.environment.getPollManager().getPoll(5)).thenReturn(null);
        this.ask(5);
        verify(this.client, times(2)).sendResponse(isA(PollErrorComposer.class));
    }

    @Test
    void aRunningPollIsAnswered() throws Exception {
        when(this.room.getPollId()).thenReturn(5);
        Poll poll = mock(Poll.class);
        when(this.environment.getPollManager().getPoll(5)).thenReturn(poll);
        this.ask(5);

        verify(this.client).sendResponse(isA(PollQuestionsComposer.class));
        verify(this.client, never()).sendResponse(any(PollErrorComposer.class));
    }

    private void ask(int pollId) throws Exception {
        when(this.client.getUser().getUserInfo().getCurrentRoom()).thenReturn(this.room);
        ClientMessage packet = mock(ClientMessage.class);
        when(packet.readInt()).thenReturn(pollId);
        GetPollDataEvent event = new GetPollDataEvent();
        event.client = this.client;
        event.packet = packet;

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(this.environment);
            event.handle();
        }
    }
}
