package polaris.hotel.rooms;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import polaris.hotel.bots.Bot;
import polaris.hotel.users.UserItem;

/**
 * A bot removed from gym equipment never stepped off it, as a leaving user does: the equipment stayed taken by the
 * bot's unit and nobody could use it until the room reloaded.
 */
class RemovedBotWalksOffTest {

    @Test
    void aRemovedBotStepsOffTheItemItStoodOn() throws Exception {
        Room room = mock(Room.class);
        Field lock = Room.class.getDeclaredField("roomUnitLock");
        lock.setAccessible(true);
        lock.set(room, new Object());
        RoomUnitManager manager = new RoomUnitManager(room);
        RoomUnit unit = mock(RoomUnit.class);
        RoomTile tile = mock(RoomTile.class);
        when(unit.getCurrentLocation()).thenReturn(tile);
        when(unit.getX()).thenReturn((short) 3);
        when(unit.getY()).thenReturn((short) 4);
        UserItem equipment = mock(UserItem.class);
        when(room.getTopItemAt(3, 4)).thenReturn(equipment);
        Bot bot = mock(Bot.class);
        when(bot.getId()).thenReturn(11);
        when(bot.getRoomUnit()).thenReturn(unit);
        manager.addBot(bot);

        manager.removeBot(bot);

        verify(equipment).onWalkOff(eq(unit), eq(room), any());
    }
}
