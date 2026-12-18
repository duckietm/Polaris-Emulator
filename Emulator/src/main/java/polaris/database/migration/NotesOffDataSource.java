package polaris.database.migration;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * The migration datasource as Flyway sees it: every connection it opens first runs {@code SET SESSION sql_notes = 0}.
 * Additive migrations rely on IF [NOT] EXISTS, which MariaDB reports as a Note per skipped statement, and Flyway
 * would log each Note as a warning; real warnings (data truncation, ignored rows) are still reported. This replaces
 * Flyway's deprecated {@code initSql}, which ran the same statement on each connection; its successor, the
 * {@code afterConnect} callback, only runs on Flyway's main connection.
 */
final class NotesOffDataSource implements DataSource {
    static final String NOTES_OFF = "SET SESSION sql_notes = 0";

    private final DataSource delegate;

    NotesOffDataSource(DataSource delegate) {
        this.delegate = delegate;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return notesOff(this.delegate.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return notesOff(this.delegate.getConnection(username, password));
    }

    private static Connection notesOff(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(NOTES_OFF);
            return connection;
        } catch (SQLException | RuntimeException e) {
            try {
                connection.close();
            } catch (SQLException closing) {
                e.addSuppressed(closing);
            }
            throw e;
        }
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {
        return this.delegate.getLogWriter();
    }

    @Override
    public void setLogWriter(PrintWriter out) throws SQLException {
        this.delegate.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(int seconds) throws SQLException {
        this.delegate.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {
        return this.delegate.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        return this.delegate.getParentLogger();
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        return iface.isInstance(this) ? iface.cast(this) : this.delegate.unwrap(iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) throws SQLException {
        return iface.isInstance(this) || this.delegate.isWrapperFor(iface);
    }
}
