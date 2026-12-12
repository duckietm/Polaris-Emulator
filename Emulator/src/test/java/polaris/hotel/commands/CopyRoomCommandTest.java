package polaris.hotel.commands;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import polaris.hotel.rooms.RoomCopier;

/** The copy is one transaction: it is committed whole or rolled back, whatever stops it. */
class CopyRoomCommandTest {

    @Test
    void anUncheckedFailureRollsBackBeforeAutoCommitReturns() throws Exception {
        Connection connection = mock(Connection.class);

        try (MockedStatic<RoomCopier> copier = mockStatic(RoomCopier.class)) {
            copier.when(() -> RoomCopier.copy(any(), anyInt(), anyInt(), anyString()))
                    .thenThrow(new IllegalStateException("item row without a base item"));

            assertThrows(IllegalStateException.class, () -> CopyRoomCommand.copy(connection, 1, 2, "owner"));
        }

        InOrder order = inOrder(connection);
        order.verify(connection).setAutoCommit(false);
        order.verify(connection).rollback();
        order.verify(connection).setAutoCommit(true);
        verify(connection, never()).commit();
    }

    @Test
    void aSqlFailureRollsBack() throws Exception {
        Connection connection = mock(Connection.class);

        try (MockedStatic<RoomCopier> copier = mockStatic(RoomCopier.class)) {
            copier.when(() -> RoomCopier.copy(any(), anyInt(), anyInt(), anyString()))
                    .thenThrow(new SQLException("lock wait timeout"));

            assertThrows(SQLException.class, () -> CopyRoomCommand.copy(connection, 1, 2, "owner"));
        }

        verify(connection).rollback();
        verify(connection, never()).commit();
    }

    @Test
    void aCompletedCopyIsCommittedAndNotRolledBack() throws Exception {
        Connection connection = mock(Connection.class);
        RoomCopier.Result result = new RoomCopier.Result(9, 12, 1);

        try (MockedStatic<RoomCopier> copier = mockStatic(RoomCopier.class)) {
            copier.when(() -> RoomCopier.copy(any(), anyInt(), anyInt(), anyString()))
                    .thenReturn(result);

            assertSame(result, CopyRoomCommand.copy(connection, 1, 2, "owner"));
        }

        InOrder order = inOrder(connection);
        order.verify(connection).commit();
        order.verify(connection).setAutoCommit(true);
        verify(connection, never()).rollback();
    }
}
