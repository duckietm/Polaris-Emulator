package polaris.messages.incoming.wired;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomWiredRuntime;
import polaris.hotel.rooms.WiredOpacityState;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.ClientMessage;
import polaris.messages.outgoing.MessageComposer;

class WiredFeatureCapabilitiesEventTest {

    @Test
    void supportedClientReceivesItsAuthoritativeRoomSnapshot() throws Exception {
        Fixture fixture = fixture();
        when(fixture.runtime.opacitySnapshot(77)).thenReturn(List.of(new WiredOpacityState(901, false, 35, true)));

        WiredFeatureCapabilitiesEvent event =
                event(fixture, GameClient.WIRED_FEATURE_PROTOCOL_VERSION, GameClient.WIRED_FEATURE_OPACITY);
        event.handle();

        verify(fixture.runtime).opacitySnapshot(77);
        verify(fixture.client).sendResponse(any(MessageComposer.class));
        assertEquals(500, event.getRatelimit());
    }

    @Test
    void unsupportedClientNeverReceivesANewPacketFamily() throws Exception {
        Fixture unsupported = fixture();
        event(unsupported, 0, Integer.MAX_VALUE).handle();
        verify(unsupported.client, never()).sendResponse(any(MessageComposer.class));
    }

    @Test
    void capabilitiesSentBeforeTheRoomIsEnteredAreKept() throws Exception {
        Fixture fixture = fixture();
        when(fixture.client.getUser().getUserInfo().getCurrentRoom()).thenReturn(null);

        event(fixture, GameClient.WIRED_FEATURE_PROTOCOL_VERSION, GameClient.WIRED_FEATURE_OPACITY)
                .handle();

        verify(fixture.client)
                .setWiredFeatureCapabilities(
                        GameClient.WIRED_FEATURE_PROTOCOL_VERSION, GameClient.WIRED_FEATURE_OPACITY);
        verify(fixture.client, never()).sendResponse(any(MessageComposer.class));
    }

    @Test
    void truncatedPacketDoesNotChangeCapabilitiesOrReadRoomState() throws Exception {
        Fixture fixture = fixture();
        WiredFeatureCapabilitiesEvent event = new WiredFeatureCapabilitiesEvent();
        event.client = fixture.client;
        event.packet = new ClientMessage(0, Unpooled.buffer().writeInt(1));

        event.handle();

        verify(fixture.client, never()).setWiredFeatureCapabilities(1, 0);
        verify(fixture.runtime, never()).opacitySnapshot(anyInt());
    }

    private static WiredFeatureCapabilitiesEvent event(Fixture fixture, int version, int capabilities) {
        WiredFeatureCapabilitiesEvent event = new WiredFeatureCapabilitiesEvent();
        event.client = fixture.client;
        event.packet = new ClientMessage(0, Unpooled.buffer().writeInt(version).writeInt(capabilities));
        return event;
    }

    private static Fixture fixture() {
        GameClient client = mock(GameClient.class);
        doCallRealMethod().when(client).setWiredFeatureCapabilities(anyInt(), anyInt());
        doCallRealMethod().when(client).supportsWiredFeature(anyInt(), anyInt());
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        Room room = mock(Room.class);
        RoomWiredRuntime runtime = mock(RoomWiredRuntime.class);
        when(client.getUser()).thenReturn(user);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getCurrentRoom()).thenReturn(room);
        when(info.getId()).thenReturn(77);
        when(room.getWiredRuntime()).thenReturn(runtime);
        return new Fixture(client, room, runtime);
    }

    private record Fixture(GameClient client, Room room, RoomWiredRuntime runtime) {}
}
