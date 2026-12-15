package polaris.messages.incoming.rooms.bots;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import polaris.hotel.bots.Bot;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.ClientMessage;

/** A bot was set down on a player or another bot, and at floor height under the furni on the tile. */
class MoveBotEventTest {
    private final Room room = mock(Room.class);
    private final RoomUnit unit = spy(new RoomUnit());
    private final RoomTile home = new RoomTile((short) 1, (short) 1, (short) 0, RoomTileState.OPEN, true);
    private final RoomTile target = new RoomTile((short) 2, (short) 1, (short) 0, RoomTileState.OPEN, true);
    private final GameClient client = mock(GameClient.class);

    MoveBotEventTest() {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        Bot bot = mock(Bot.class);
        RoomLayout layout = mock(RoomLayout.class);
        when(this.client.getUser()).thenReturn(user);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(7);
        when(info.getCurrentRoom()).thenReturn(this.room);
        when(this.room.getBot(3)).thenReturn(bot);
        when(this.room.getLayout()).thenReturn(layout);
        when(layout.getTile((short) 1, (short) 1)).thenReturn(this.home);
        when(layout.getTile((short) 2, (short) 1)).thenReturn(this.target);
        when(bot.getOwnerId()).thenReturn(7);
        when(bot.getRoomUnit()).thenReturn(this.unit);
        // Stopping a walk asks the plugins; there are none in a test.
        doNothing().when(this.unit).stopWalking();
        this.unit.setLocation(this.home);
        this.unit.setPreviousLocation(this.home);
    }

    private void move(int x, int y) throws Exception {
        ByteBuf buffer = Unpooled.buffer();
        buffer.writeInt(3).writeInt(x).writeInt(y).writeInt(2);
        MoveBotEvent handler = new MoveBotEvent();
        handler.client = this.client;
        handler.packet = new ClientMessage(0, buffer);
        handler.handle();
    }

    @Test
    void aTakenTileIsRefused() throws Exception {
        when(this.room.hasUsersAt(2, 1)).thenReturn(true);

        this.move(2, 1);

        assertSame(this.home, this.unit.getCurrentLocation());
    }

    @Test
    void theBotTurnsOnItsOwnTileAndStandsOnTheFurni() throws Exception {
        when(this.room.hasBotsAt(1, 1)).thenReturn(true);
        when(this.room.getTopHeightAt(1, 1)).thenReturn(1.5);

        this.move(1, 1);

        assertSame(this.home, this.unit.getCurrentLocation());
        assertEquals(1.5, this.unit.getZ());
        assertEquals(2, this.unit.getBodyRotation().getValue());
    }
}
