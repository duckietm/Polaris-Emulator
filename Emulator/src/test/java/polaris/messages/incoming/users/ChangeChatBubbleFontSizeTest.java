package polaris.messages.incoming.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.ClientMessage;

/** The chat text size travels as an optional second int behind the chat style, as AIR sends it. */
class ChangeChatBubbleFontSizeTest {

    private final UserStats stats = mock(UserStats.class);

    private void change(int... values) throws Exception {
        User user = mock(User.class);
        when(user.getUserStats()).thenReturn(this.stats);
        when(user.hasPermission(Permission.ACC_ANYCHATCOLOR)).thenReturn(true);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);
        ByteBuf buffer = Unpooled.buffer();
        for (int value : values) {
            buffer.writeInt(value);
        }

        ChangeChatBubbleEvent event = new ChangeChatBubbleEvent();
        event.client = client;
        event.packet = new ClientMessage(0, buffer);
        event.handle();
    }

    @Test
    void storesTheSizeWithTheStyle() throws Exception {
        this.change(0, 3);

        verify(this.stats).saveChatFontSize(3);
        assertEquals(RoomChatMessageBubbles.getBubble(0), this.stats.chatColor);
    }

    @Test
    void anOlderClientLeavesTheSizeAlone() throws Exception {
        this.change(0);

        verify(this.stats).saveChatFontSize(UserPreferencePackets.CHAT_FONT_SIZE_UNSET);
        assertEquals(RoomChatMessageBubbles.getBubble(0), this.stats.chatColor);
    }
}
