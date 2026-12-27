package polaris.hotel.items.interactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.rooms.items.lovelock.LoveLockFurniStartComposer;

/** Saying yes before anyone joined closed the first player's window for good, and the lock with it. */
class LoveLockEarlyAnswerTest {
    private final Room room = mock(Room.class);
    private final Map<Integer, Integer> asked = new HashMap<>();
    private final InteractionLoveLock lock = new InteractionLoveLock(5, 1, mock(Item.class), "0", 0, 0);

    private GameClient player(int id) {
        GameClient client = mock(GameClient.class);
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        RoomUnit unit = mock(RoomUnit.class);
        RoomLayout layout = mock(RoomLayout.class);
        RoomTile tile = mock(RoomTile.class);
        when(layout.getTile(anyShort(), anyShort())).thenReturn(tile);
        when(this.room.getLayout()).thenReturn(layout);
        when(client.getUser()).thenReturn(user);
        when(user.getClient()).thenReturn(client);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getRoomUnit()).thenReturn(unit);
        when(unit.getCurrentLocation()).thenReturn(tile);
        when(info.getId()).thenReturn(id);
        when(this.room.getUser(id)).thenReturn(user);
        doAnswer(i -> {
                    if (i.getArgument(0) instanceof LoveLockFurniStartComposer) this.asked.merge(id, 1, Integer::sum);
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));
        return client;
    }

    @Test
    void theFirstPlayerIsAskedAgainOnceSomebodyJoins() throws Exception {
        GameClient first = this.player(1);
        GameClient second = this.player(2);

        this.lock.onClick(first, this.room, new Object[0]);
        this.lock.answeredAlone();
        this.lock.onClick(second, this.room, new Object[0]);

        assertEquals(2, this.asked.get(1));
        assertEquals(1, this.asked.get(2));
    }

    @Test
    void clickingAgainBringsTheQuestionBackUntilItIsAnswered() throws Exception {
        GameClient first = this.player(1);

        this.lock.onClick(first, this.room, new Object[0]);
        this.lock.onClick(first, this.room, new Object[0]);
        assertEquals(2, this.asked.get(1));

        this.lock.userOneConfirmed = true;
        this.lock.onClick(first, this.room, new Object[0]);
        assertEquals(2, this.asked.get(1));
    }

    @Test
    void withTheSettingOnTheOwnerHasToTakePart() throws Exception {
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getBoolean(InteractionLoveLock.OWNER_SETTING, false)).thenReturn(true);
        InteractionLoveLock owned = new InteractionLoveLock(6, 9, mock(Item.class), "0", 0, 0);
        GameClient first = this.player(1);
        GameClient second = this.player(2);
        GameClient owner = this.player(9);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);

            owned.onClick(first, this.room, new Object[0]);
            owned.onClick(second, this.room, new Object[0]);
            assertEquals(0, owned.userTwoId);

            owned.onClick(owner, this.room, new Object[0]);
            assertEquals(9, owned.userTwoId);
        }
    }

    @Test
    void withTheSettingOffAnyTwoPlayersMayLockIt() throws Exception {
        InteractionLoveLock owned = new InteractionLoveLock(6, 9, mock(Item.class), "0", 0, 0);

        owned.onClick(this.player(1), this.room, new Object[0]);
        owned.onClick(this.player(2), this.room, new Object[0]);

        assertEquals(2, owned.userTwoId);
    }
}
