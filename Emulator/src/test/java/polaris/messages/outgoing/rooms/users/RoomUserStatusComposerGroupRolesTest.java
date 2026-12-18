package polaris.messages.outgoing.rooms.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.guilds.invitations.RoomGroupRoles;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.users.User;

class RoomUserStatusComposerGroupRolesTest {
    private static User user(Room room) {
        RoomUnit unit = new RoomUnit();
        unit.setId(7);
        unit.setPreviousLocation(new RoomTile());
        unit.setHeadRotation(RoomUserRotation.EAST);
        unit.setBodyRotation(RoomUserRotation.EAST);
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getRoomUnit()).thenReturn(unit);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(room);
        return user;
    }

    /** Skips the header and the one status record, leaving what follows it. */
    private static ByteBuf afterRecord(RoomUserStatusComposer composer) {
        ByteBuf packet = composer.compose().get();
        packet.skipBytes(6);
        assertEquals(1, packet.readInt());
        assertEquals(7, packet.readInt());
        packet.skipBytes(8);
        skipString(packet);
        packet.skipBytes(8);
        skipString(packet);
        return packet;
    }

    private static void skipString(ByteBuf packet) {
        int length = packet.readUnsignedShort();
        packet.readCharSequence(length, StandardCharsets.UTF_8);
    }

    @Test
    void aNormalStatusUpdateEndsAfterTheRecords() {
        ByteBuf packet = afterRecord(new RoomUserStatusComposer(List.of(user(null))));

        assertEquals(0, packet.readableBytes());
    }

    @Test
    void aRoleUpdateAddsTheRoleOfEachUserAfterTheRecords() {
        ByteBuf packet = afterRecord(RoomUserStatusComposer.withGroupRoles(user(null)));

        assertEquals(1, packet.readInt());
        assertEquals(7, packet.readInt());
        assertEquals(RoomGroupRoles.NONE, packet.readInt());
        assertEquals(0, packet.readableBytes());
    }

    @Test
    void theRoleGoesOnlyToTheRoomOfThatGroup() {
        Room groupRoom = mock(Room.class);
        when(groupRoom.getGuildId()).thenReturn(12);
        Room otherRoom = mock(Room.class);
        when(otherRoom.getGuildId()).thenReturn(13);

        RoomGroupRoles.refresh(user(groupRoom), 12);
        RoomGroupRoles.refresh(user(otherRoom), 12);
        RoomGroupRoles.refresh(user(null), 12);

        verify(groupRoom).sendComposer(any());
        verify(otherRoom, never()).sendComposer(any());
    }
}
