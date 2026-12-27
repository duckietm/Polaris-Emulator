package polaris.messages.incoming.rooms.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.users.MutedWhisperComposer;

class MutedChatTest {
    private final GameClient client = mock(GameClient.class);
    private final UserStats stats = mock(UserStats.class);
    private final User user = mock(User.class);

    MutedChatTest() {
        when(this.user.getClient()).thenReturn(this.client);
        when(this.user.getUserStats()).thenReturn(this.stats);
    }

    @Test
    void aMutedPlayerIsToldHowLongItStillTakes() {
        when(this.stats.remainingMuteTime()).thenReturn(90);

        assertTrue(MutedChat.refuse(this.user));

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.client).sendResponse(sent.capture());
        assertEquals(90, ((MutedWhisperComposer) sent.getValue()).getSeconds());
    }

    @Test
    void anyoneElseTalksOn() {
        when(this.stats.allowTalk()).thenReturn(true);

        assertFalse(MutedChat.refuse(this.user));
        verify(this.client, never()).sendResponse(any(MessageComposer.class));
    }
}
