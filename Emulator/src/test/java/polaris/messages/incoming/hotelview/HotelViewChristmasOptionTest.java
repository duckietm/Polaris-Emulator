package polaris.messages.incoming.hotelview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.hotelview.HotelViewManager;
import polaris.hotel.hotelview.HotelViewScene;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.ClientMessage;
import polaris.messages.outgoing.hotelview.HotelViewLandingComposer;

class HotelViewChristmasOptionTest {

    private static HotelViewScene scene(boolean backgroundUnderToolbar, boolean christmasEnabled) {
        return new HotelViewScene(
                "bg.png",
                "",
                "",
                "",
                1,
                2,
                3,
                4,
                5,
                6,
                7,
                8,
                false,
                "latest_registered",
                0,
                List.of(),
                backgroundUnderToolbar,
                christmasEnabled);
    }

    private static void string(ByteBuf buffer, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        buffer.writeShort(bytes.length);
        buffer.writeBytes(bytes);
    }

    /** What the client's save-scene composer sends; older clients stop before the toolbar or the Christmas flag. */
    private static ClientMessage saveScenePacket(Boolean backgroundUnderToolbar, Boolean christmasEnabled) {
        ByteBuf buffer = Unpooled.buffer();
        for (String url : new String[] {"new-bg.png", "", "", ""}) string(buffer, url);
        for (int i = 0; i < 8; i++) buffer.writeInt(-1);
        buffer.writeBoolean(false);
        string(buffer, "latest_registered");
        buffer.writeInt(0);
        if (backgroundUnderToolbar != null) buffer.writeBoolean(backgroundUnderToolbar);
        if (christmasEnabled != null) buffer.writeBoolean(christmasEnabled);
        return new ClientMessage(0, buffer);
    }

    private static HotelViewScene save(ClientMessage packet, HotelViewScene current) {
        User user = mock(User.class);
        when(user.hasPermission(Permission.ACC_HOTELVIEW_EDIT)).thenReturn(true);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);
        HotelViewManager manager = mock(HotelViewManager.class);
        when(manager.getScene()).thenReturn(current);
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getHotelViewManager()).thenReturn(manager);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);

            HotelViewLandingSaveSceneEvent handler = new HotelViewLandingSaveSceneEvent();
            handler.client = client;
            handler.packet = packet;
            handler.handle();
        }

        ArgumentCaptor<HotelViewScene> saved = ArgumentCaptor.forClass(HotelViewScene.class);
        verify(manager).saveScene(saved.capture());
        return saved.getValue();
    }

    @Test
    void theLandingViewEndsWithTheChristmasFlag() {
        ByteBuf on = new HotelViewLandingComposer(false, scene(true, true), List.of())
                .compose()
                .get();

        assertEquals(1, on.getByte(on.writerIndex() - 1));
        assertEquals(1, on.getByte(on.writerIndex() - 2));

        ByteBuf off = new HotelViewLandingComposer(false, scene(true, false), List.of())
                .compose()
                .get();

        assertEquals(0, off.getByte(off.writerIndex() - 1));
    }

    @Test
    void savingTheSceneStoresTheChristmasFlag() {
        HotelViewScene saved = save(saveScenePacket(false, true), scene(true, false));

        assertTrue(saved.christmasEnabled());
        assertFalse(saved.backgroundUnderToolbar());
        assertEquals("new-bg.png", saved.backgroundUrl());
    }

    @Test
    void aClientWithoutTheOptionKeepsTheCurrentChoice() {
        assertTrue(save(saveScenePacket(true, null), scene(true, true)).christmasEnabled());
        assertFalse(save(saveScenePacket(true, null), scene(true, false)).christmasEnabled());
        assertTrue(save(saveScenePacket(null, null), scene(false, true)).christmasEnabled());
    }

    @Test
    void theSceneWithoutTheOptionLeavesTheDecorationOff() {
        HotelViewScene older = new HotelViewScene(
                "", "", "", "", -1, -1, -1, -1, -1, -1, -1, -1, false, "latest_registered", 0, List.of(), true);

        assertFalse(older.christmasEnabled());
        assertFalse(HotelViewScene.EMPTY.christmasEnabled());
    }
}
