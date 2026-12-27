package polaris.messages.incoming.friends;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.quests.QuestProgressEvents;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.Incoming;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.friends.StalkErrorComposer;
import polaris.messages.outgoing.rooms.ForwardToRoomComposer;

/** The mod tools' "Visit" goes to a user who is no friend; nobody else can. */
class StalkByModeratorTest {
    private static final int TARGET = 20;

    private static MessageComposer answer(boolean moderator) throws Exception {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getMessenger().getFriend(TARGET)).thenReturn(null);
        when(user.hasPermission(Permission.ACC_SUPPORTTOOL)).thenReturn(moderator);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(null);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);

        Room room = mock(Room.class);
        when(room.getId()).thenReturn(55);
        User target = mock(User.class, RETURNS_DEEP_STUBS);
        when(target.isOnline()).thenReturn(true);
        when(target.getUserInfo().getCurrentRoom()).thenReturn(room);
        GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        when(environment.getUserManager().getUser(TARGET)).thenReturn(target);

        ByteBuf buffer = Unpooled.buffer().writeInt(TARGET);
        StalkFriendEvent handler = new StalkFriendEvent();
        handler.client = client;
        handler.packet = new ClientMessage(Incoming.StalkFriendEvent, buffer);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<QuestProgressEvents> quests = mockStatic(QuestProgressEvents.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
            handler.handle();
            quests.verify(() -> QuestProgressEvents.progress(any(User.class), any(), anyInt()), never());
        }

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client).sendResponse(sent.capture());
        return sent.getValue();
    }

    @Test
    void aModeratorFollowsAnyone() throws Exception {
        assertInstanceOf(ForwardToRoomComposer.class, answer(true));
    }

    @Test
    void everyoneElseNeedsAFriend() throws Exception {
        assertInstanceOf(StalkErrorComposer.class, answer(false));
    }
}
