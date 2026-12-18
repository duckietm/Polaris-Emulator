package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

class NotesOffDataSourceTest {
    private final List<String> executed = new ArrayList<>();
    private boolean closed;
    private boolean failStatement;

    private Connection connection() {
        Statement statement = (Statement) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {Statement.class}, (_, method, args) -> {
                    if (method.getName().equals("execute")) {
                        if (this.failStatement) {
                            throw new SQLException("denied");
                        }
                        this.executed.add((String) args[0]);
                        return false;
                    }
                    return null;
                });
        return (Connection) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {Connection.class}, (_, method, _) -> {
                    switch (method.getName()) {
                        case "createStatement":
                            return statement;
                        case "close":
                            this.closed = true;
                            return null;
                        default:
                            return null;
                    }
                });
    }

    private DataSource dataSource(Connection connection) {
        return (DataSource) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] {DataSource.class},
                (_, method, _) -> method.getName().equals("getConnection") ? connection : null);
    }

    @Test
    void everyConnectionStartsWithNotesOff() throws SQLException {
        Connection connection = this.connection();
        NotesOffDataSource dataSource = new NotesOffDataSource(this.dataSource(connection));

        assertSame(connection, dataSource.getConnection());
        assertSame(connection, dataSource.getConnection("user", "secret"));
        assertEquals(List.of(NotesOffDataSource.NOTES_OFF, NotesOffDataSource.NOTES_OFF), this.executed);
    }

    @Test
    void aConnectionThatCannotTurnNotesOffIsClosedAndTheErrorReported() {
        this.failStatement = true;
        NotesOffDataSource dataSource = new NotesOffDataSource(this.dataSource(this.connection()));

        assertThrows(SQLException.class, dataSource::getConnection);
        assertTrue(this.closed);
    }
}
