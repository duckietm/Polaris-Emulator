package polaris.messages.incoming.friends;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.messenger.Messenger;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.users.User;
import polaris.messages.ClientMessage;

/** Asking somebody who already asked you accepts their request; it used to be dropped without an answer. */
class FriendRequestMutualTest {
    private static final int SELF = 1;
    private static final int TARGET = 9;

    @Test
    void theirRequestIsAcceptedEvenWhenTheyTakeNoRequests() throws Exception {
        User user = user(SELF);
        User target = user(TARGET);
        target.getUserStats().blockFriendRequests = true;
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);

        FriendRequestEvent event = new FriendRequestEvent();
        event.client = client;
        byte[] name = "Lotte".getBytes(StandardCharsets.UTF_8);
        event.packet =
                new ClientMessage(0, Unpooled.buffer().writeShort(name.length).writeBytes(name));

        try (MockedStatic<Messenger> messenger = mockStatic(Messenger.class);
                MockedStatic<RankLimits> limits = mockStatic(RankLimits.class);
                MockedStatic<Emulator> emulator = mockStatic(Emulator.class, RETURNS_DEEP_STUBS)) {
            messenger.when(() -> Messenger.friendRequested(SELF, TARGET)).thenReturn(true);
            limits.when(() -> RankLimits.friends(any(User.class))).thenReturn(10);
            emulator.when(() -> Emulator.getGameServer().getGameClientManager().getUser("Lotte"))
                    .thenReturn(target);

            event.handle();

            verify(user.getMessenger()).acceptFriendRequest(TARGET, SELF);
            messenger.verify(() -> Messenger.makeFriendRequest(anyInt(), anyInt()), never());
        }
        verify(client, never()).sendResponse(any(polaris.messages.outgoing.MessageComposer.class));
    }

    private static User user(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        when(user.getMessenger().getFriends()).thenReturn(new ConcurrentHashMap<>());
        when(user.hasPermission(anyString())).thenReturn(false);
        return user;
    }
}
