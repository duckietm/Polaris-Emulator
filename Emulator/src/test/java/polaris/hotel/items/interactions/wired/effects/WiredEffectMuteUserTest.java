package polaris.hotel.items.interactions.wired.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.base;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.context;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.json;
import static polaris.hotel.items.interactions.wired.effects.WiredEffectTestFixtures.row;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatManager;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/**
 * "Mute user" clamps its length on save and on execute but not on load, used the user's client
 * without checking it was still there, and could carry a null message after a short legacy row.
 */
class WiredEffectMuteUserTest {

    @Test
    void aStoredLengthPastTheCapLoadsClamped() throws Exception {
        WiredEffectMuteUser box = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);

        box.loadWiredData(row("{\"delay\":0,\"length\":99999,\"userSource\":0}"), null);

        assertEquals(24 * 60, json(box).get("length").getAsInt());
    }

    @Test
    void aRowWithoutAMessageLoadsAnEmptyOne() throws Exception {
        WiredEffectMuteUser box = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);

        box.loadWiredData(row("{\"delay\":0,\"length\":5,\"userSource\":0}"), null);

        assertEquals("", json(box).get("message").getAsString());
    }

    @Test
    void aUserWhoseClientIsGoneIsStillMutedAndNothingFails() throws Exception {
        Room room = mock(Room.class);
        RoomUnit unit = mock(RoomUnit.class);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(mock(UserInfo.class));
        when(room.getUser(unit)).thenReturn(user);
        WiredEffectMuteUser box = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);
        box.loadWiredData(row("{\"delay\":0,\"length\":5,\"message\":\"Quiet\",\"userSource\":0}"), room);

        box.execute(context(room, unit));

        verify(room).muteUser(user, 5);
    }

    private static User inRoom(Room room, RoomUnit unit) {
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(mock(UserInfo.class));
        when(room.getUser(unit)).thenReturn(user);
        return user;
    }

    private static WiredEffectMuteUser boxOf(Room room, int minutes) throws Exception {
        WiredEffectMuteUser box = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);
        box.loadWiredData(row("{\"delay\":0,\"length\":" + minutes + ",\"message\":\"\",\"userSource\":0}"), room);
        return box;
    }

    @Test
    void staffWhoCannotBeKickedAreNotMutedByAWiredEither() throws Exception {
        Room room = mock(Room.class);
        RoomUnit unit = mock(RoomUnit.class);
        User user = inRoom(room, unit);
        when(user.hasPermission(Permission.ACC_UNKICKABLE)).thenReturn(true);

        boxOf(room, 5).execute(context(room, unit));

        verify(room, never()).muteUser(any(), anyInt());
    }

    @Test
    void aShortBoxDoesNotCutALongerMuteShort() throws Exception {
        Room room = mock(Room.class);
        RoomUnit unit = mock(RoomUnit.class);
        User user = inRoom(room, unit);
        RoomChatManager chat = mock(RoomChatManager.class);
        when(room.getChatManager()).thenReturn(chat);
        when(room.isMuted(user)).thenReturn(true);
        when(chat.getMuteTimeRemaining(user)).thenReturn(600 * 60);

        boxOf(room, 1).execute(context(room, unit));

        verify(room, never()).muteUser(any(), anyInt());
    }

    @Test
    void aLongerBoxStillExtendsAShortMute() throws Exception {
        Room room = mock(Room.class);
        RoomUnit unit = mock(RoomUnit.class);
        User user = inRoom(room, unit);
        RoomChatManager chat = mock(RoomChatManager.class);
        when(room.getChatManager()).thenReturn(chat);
        when(room.isMuted(user)).thenReturn(true);
        when(chat.getMuteTimeRemaining(user)).thenReturn(30);

        boxOf(room, 5).execute(context(room, unit));

        verify(room).muteUser(user, 5);
    }

    @Test
    void savingCapsTheReasonAndKeepsAtLeastOneMinute() throws Exception {
        WiredEffectMuteUser box = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);

        box.saveData(new WiredSettings(new int[] {0}, "x".repeat(500), new int[0], 0), null);

        assertEquals(100, json(box).get("message").getAsString().length());
        assertEquals(1, json(box).get("length").getAsInt());
    }

    @Test
    void aSaveKeepsToTheEditorsTenMinutesButAnOlderLongerBoxStillLoads() throws Exception {
        WiredEffectMuteUser saved = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);
        saved.saveData(new WiredSettings(new int[] {999}, "", new int[0], 0), null);
        assertEquals(10, json(saved).get("length").getAsInt());

        WiredEffectMuteUser older = new WiredEffectMuteUser(1, 1, base(), "", 0, 0);
        older.loadWiredData(row("{\"delay\":0,\"length\":60,\"userSource\":0}"), null);
        assertEquals(60, json(older).get("length").getAsInt());
    }
}
