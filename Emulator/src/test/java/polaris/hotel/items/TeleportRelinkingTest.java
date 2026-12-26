package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionArrow;
import polaris.hotel.items.interactions.InteractionTeleport;
import polaris.hotel.items.interactions.InteractionWiredRoomLinker;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

class TeleportRelinkingTest {
    private static final int OWNER = 7;

    private final DataSource dataSource = mock(DataSource.class);
    private final Connection connection = mock(Connection.class);
    private final PreparedStatement statement = mock(PreparedStatement.class);
    private final ResultSet partners = mock(ResultSet.class);
    private final Room room = mock(Room.class);
    private final InteractionTeleport a = teleport(11);
    private final InteractionTeleport b = teleport(12);
    private final User owner = user(OWNER);

    @BeforeEach
    void setUp() throws Exception {
        when(this.dataSource.getConnection()).thenReturn(this.connection);
        when(this.connection.getAutoCommit()).thenReturn(true);
        when(this.connection.prepareStatement(anyString())).thenReturn(this.statement);
        when(this.statement.executeQuery()).thenReturn(this.partners);
        when(this.room.getId()).thenReturn(41);
        when(this.room.getUserItem(11)).thenReturn(this.a);
        when(this.room.getUserItem(12)).thenReturn(this.b);
    }

    private static InteractionTeleport teleport(int id) {
        InteractionTeleport teleport = mock(InteractionTeleport.class);
        when(teleport.getId()).thenReturn(id);
        when(teleport.getUserId()).thenReturn(OWNER);
        return teleport;
    }

    private static User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    @Test
    void onlyTheOwnersOwnTeleportsProperMayBeRelinked() {
        assertTrue(TeleportRelinking.isRelinkableBy(this.a, this.owner));
        assertFalse(TeleportRelinking.isRelinkableBy(this.a, user(9)));
        InteractionArrow linker = mock(InteractionArrow.class);
        when(linker.getUserId()).thenReturn(OWNER);
        assertFalse(TeleportRelinking.isRelinkableBy(linker, this.owner));
        InteractionWiredRoomLinker wiredLinker = mock(InteractionWiredRoomLinker.class);
        when(wiredLinker.getUserId()).thenReturn(OWNER);
        assertFalse(TeleportRelinking.isRelinkableBy(wiredLinker, this.owner));
        when(this.b.isTemporary()).thenReturn(true);
        assertFalse(TeleportRelinking.isRelinkableBy(this.b, this.owner));
    }

    @Test
    void pairsTheTwoAndLeavesTheirOldPartnersUnpaired() throws Exception {
        // a was paired with 20, which stands loaded in another room.
        when(this.partners.next()).thenReturn(true, false);
        when(this.partners.getInt("teleport_one_id")).thenReturn(11);
        when(this.partners.getInt("teleport_two_id")).thenReturn(20);
        Room other = mock(Room.class);
        InteractionTeleport oldPartner = teleport(20);
        when(other.getUserItem(20)).thenReturn(oldPartner);

        assertEquals(
                TeleportRelinking.SUCCESS,
                TeleportRelinking.relink(this.owner, this.room, 11, 12, List.of(other), this.dataSource));

        verify(this.connection).commit();
        verify(oldPartner).setTargetId(0);
        verify(this.a).setTargetId(12);
        verify(this.a).setTargetRoomId(41);
        verify(this.b).setTargetId(11);
    }

    @Test
    void refusesItselfSomeoneElsesTeleportOrOneInUse() throws Exception {
        assertEquals(
                TeleportRelinking.FAILED,
                TeleportRelinking.relink(this.owner, this.room, 11, 11, List.of(), this.dataSource));
        assertEquals(
                TeleportRelinking.FAILED,
                TeleportRelinking.relink(user(9), this.room, 11, 12, List.of(), this.dataSource));
        when(this.b.isInUse()).thenReturn(true);
        assertEquals(
                TeleportRelinking.FAILED,
                TeleportRelinking.relink(this.owner, this.room, 11, 12, List.of(), this.dataSource));
        assertEquals(
                TeleportRelinking.FAILED,
                TeleportRelinking.relink(this.owner, this.room, 11, 99, List.of(), this.dataSource));

        verify(this.dataSource, never()).getConnection();
    }
}
