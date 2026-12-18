package polaris.messages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.guilds.GuildPart;
import polaris.hotel.rooms.RoomChatMessage;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.incoming.users.SaveUserVolumesEvent;
import polaris.messages.outgoing.wiredofficial.WiredGroupsComposer;
import polaris.messages.outgoing.wiredofficial.WiredSamplePlayComposer;
import polaris.plugin.PluginManager;

/** The packets of the simple official wired boxes: sample play, group list, the chat tail and the WIRED volume. */
class WiredSimplePacketsTest {
    private static ByteBuf body(ServerMessage message) {
        ByteBuf buffer = message.get();
        buffer.skipBytes(4);
        return buffer;
    }

    private static String string(ByteBuf in) {
        byte[] bytes = new byte[in.readUnsignedShort()];
        in.readBytes(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    void theSamplePacketCarriesRoomAndSample() {
        ByteBuf in = body(new WiredSamplePlayComposer(77, 738).compose());
        assertEquals(2303, in.readShort());
        assertEquals(77, in.readInt());
        assertEquals(738, in.readInt());
        assertFalse(in.isReadable());
    }

    @Test
    void theGroupListCarriesAirsFullEntry() {
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(12);
        when(guild.getName()).thenReturn("Builders");
        when(guild.getBadge()).thenReturn("b0503Xs09114");
        when(guild.getColorOne()).thenReturn(3);
        when(guild.getColorTwo()).thenReturn(4);
        when(guild.getOwnerId()).thenReturn(5);
        when(guild.hasForum()).thenReturn(true);
        GuildManager manager = mock(GuildManager.class);
        GuildPart symbol = new GuildPart(3, "ffffff", "");
        GuildPart background = new GuildPart(4, "000000", "");
        when(manager.getSymbolColor(3)).thenReturn(symbol);
        when(manager.getBackgroundColor(4)).thenReturn(background);
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getGuildManager()).thenReturn(manager);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::gameEnvironment).thenReturn(environment);
            ByteBuf in = body(new WiredGroupsComposer(List.of(guild), 12).compose());
            assertEquals(9488, in.readShort());
            assertEquals(1, in.readInt());
            assertEquals(12, in.readInt());
            assertEquals("Builders", string(in));
            assertEquals("b0503Xs09114", string(in));
            assertEquals("ffffff", string(in));
            assertEquals("000000", string(in));
            assertTrue(in.readBoolean());
            assertEquals(5, in.readInt());
            assertTrue(in.readBoolean());
            assertFalse(in.isReadable());
        }
    }

    @Test
    void aChatLineEndsWithTheSpeechIndicator() {
        RoomUnit unit = mock(RoomUnit.class);
        when(unit.getId()).thenReturn(3);
        RoomChatMessage line = new RoomChatMessage("hi", unit, RoomChatMessageBubbles.NORMAL);
        assertEquals(-1, lastInt(line));
        line.setSpeechIndicatorColor(6);
        assertEquals(6, lastInt(line));
        assertEquals(6, lastInt(new RoomChatMessage(line)), "a copy keeps the colour");
        line.setSpeechIndicatorColor(9);
        assertEquals(-1, lastInt(line), "out of range is no indicator");
    }

    private static int lastInt(RoomChatMessage line) {
        ServerMessage message = new ServerMessage(1);
        line.serialize(message);
        ByteBuf in = message.get();
        int last = in.getInt(in.writerIndex() - 4);
        // hideUsername sits right before it.
        assertEquals(0, in.getByte(in.writerIndex() - 5));
        return last;
    }

    @Test
    void theWiredVolumeIsTheOptionalFourthInt() throws Exception {
        UserStats stats = mock(UserStats.class);
        GameClient client = clientWith(stats);
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getPluginManager).thenReturn(mock(PluginManager.class));

            handle(client, 10, 20, 30, 140);
            verify(stats).saveVolumeWired(100);
            assertEquals(10, stats.volumeSystem);
            assertEquals(20, stats.volumeFurni);
            assertEquals(30, stats.volumeTrax);

            UserStats older = mock(UserStats.class);
            handle(clientWith(older), 1, 2, 3);
            verify(older, never()).saveVolumeWired(org.mockito.ArgumentMatchers.anyInt());
            assertEquals(3, older.volumeTrax);
        }
    }

    private static GameClient clientWith(UserStats stats) {
        GameClient client = mock(GameClient.class);
        User user = mock(User.class);
        when(client.getUser()).thenReturn(user);
        when(user.getUserStats()).thenReturn(stats);
        return client;
    }

    private static void handle(GameClient client, int... volumes) throws Exception {
        ByteBuf buffer = Unpooled.buffer();
        for (int volume : volumes) buffer.writeInt(volume);
        SaveUserVolumesEvent handler = new SaveUserVolumesEvent();
        handler.client = client;
        handler.packet = new ClientMessage(0, buffer);
        handler.handle();
    }
}
