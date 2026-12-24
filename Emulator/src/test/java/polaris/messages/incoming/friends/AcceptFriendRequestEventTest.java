package polaris.messages.incoming.friends;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.messenger.Messenger;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.users.User;
import polaris.messages.ClientMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.friends.AcceptFriendResultComposer;

/** An accepted request the server refuses is named in the answer, so its row shows as failed. */
class AcceptFriendRequestEventTest {
    private static final int FULL_TARGET = 9;

    @Test
    void aTargetWithAFullListIsNamedWithTheOfficialCode() throws Exception {
        var buffer = Unpooled.buffer();
        buffer.writeInt(1);
        buffer.writeInt(FULL_TARGET);
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        User target = mock(User.class, RETURNS_DEEP_STUBS);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);
        when(user.getUserInfo().getId()).thenReturn(1);
        when(user.getMessenger().countedFriends()).thenReturn(1);
        when(target.getMessenger().countedFriends()).thenReturn(10);
        when(user.hasPermission(anyString())).thenReturn(false);
        when(target.hasPermission(anyString())).thenReturn(false);

        AcceptFriendRequestEvent event = new AcceptFriendRequestEvent();
        event.client = client;
        event.packet = new ClientMessage(0, buffer);
        try (MockedStatic<Messenger> _ = mockStatic(Messenger.class);
                MockedStatic<RankLimits> limits = mockStatic(RankLimits.class);
                MockedStatic<Emulator> emulator = mockStatic(Emulator.class, RETURNS_DEEP_STUBS)) {
            limits.when(() -> RankLimits.friends(any(User.class))).thenReturn(10);
            emulator.when(() -> Emulator.getGameEnvironment().getUserManager().getUser(FULL_TARGET))
                    .thenReturn(target);
            event.handle();
        }

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client, atLeastOnce()).sendResponse(sent.capture());
        assertEquals(
                Map.of(FULL_TARGET, 2),
                sent.getAllValues().stream()
                        .filter(AcceptFriendResultComposer.class::isInstance)
                        .map(composer -> ((AcceptFriendResultComposer) composer).getErrors())
                        .findFirst()
                        .orElseThrow());
        verify(user.getMessenger(), never()).acceptFriendRequest(anyInt(), anyInt());
    }
}
