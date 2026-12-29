package polaris.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.database.migration.MigrationRunner;
import polaris.messages.incoming.guilds.forums.GetUnreadForumsCountEvent;
import polaris.messages.incoming.guilds.forums.GuildForumListEvent;
import polaris.messages.outgoing.guilds.forums.GuildForumDataComposer;

/** The forum lists and unread counts against a real database. */
class ForumQueriesIT {
    private static final int WEEK_AGO = 1000;

    @Test
    void theListsAreOrderedAndTheCountsLeaveOutWhatTheReaderCannotSee() throws Exception {
        assumeTrue(TestDatabase.dockerAvailable(), "no database");
        try (HikariDataSource dataSource = TestDatabase.freshDatabase("forum_queries")) {
            MigrationRunner.migrate(dataSource);
            try (Connection connection = dataSource.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                for (int id = 1; id <= 4; id++) {
                    statement.execute("INSERT INTO guilds (id, user_id, name, date_created, forum, read_forum) VALUES ("
                            + id + ", 1, 'g" + id + "', 0, '1', '" + (id == 3 ? "MEMBERS" : "EVERYONE") + "')");
                    statement.execute("INSERT INTO guilds_members (guild_id, user_id, level_id) VALUES (" + id
                            + ", 50, " + (id == 4 ? 3 : id == 2 ? 1 : 2) + ")");
                }
                thread(statement, 1, 1, 1, 10);
                thread(statement, 2, 2, 1, 2000);
                thread(statement, 3, 3, 1, 1500);
                thread(statement, 4, 4, 1, 900);
                thread(statement, 5, 2, 10, 2100);
                thread(statement, 6, 1, 20, 3000);
                posts(statement, 1, 1100, 1200);
                posts(statement, 2, 1300);
                posts(statement, 3, 1300, 1400, 1500);
                posts(statement, 4, 900);
                posts(statement, 5, 2100, 2100, 2100);
                posts(statement, 6, 3000);

                String active = sql(GuildForumListEvent.class, "ACTIVE_FORUMS_SQL");
                assertEquals(List.of(1, 2), ids(connection, active, WEEK_AGO));

                String mine = sql(GuildForumListEvent.class, "MY_FORUMS_SQL");
                assertEquals(List.of(1, 2, 3), ids(connection, mine, 50));

                String unread = sql(GuildForumDataComposer.class, "UNREAD_SQL");
                assertEquals(List.of(1), ids(connection, unread, 2, 1000, "10,20"));
                assertEquals(List.of(4), ids(connection, unread, 2, 1000, "20"));
                assertEquals(List.of(4), ids(connection, unread, 2, 1000, ""));

                String forums = sql(GetUnreadForumsCountEvent.class, "QUERY");
                statement.execute("INSERT INTO guild_forum_views (user_id, guild_id, timestamp) VALUES "
                        + "(50, 1, 2000), (50, 2, 2000), (50, 3, 2000)");
                assertEquals(List.of(1), ids(connection, forums, 50, 50, 0));
                assertEquals(List.of(2), ids(connection, forums, 50, 50, 1));
            }
        }
    }

    private static void thread(Statement statement, int id, int guildId, int state, int updatedAt) throws Exception {
        statement.execute("INSERT INTO guilds_forums_threads (id, guild_id, opener_id, state, updated_at) VALUES (" + id
                + ", " + guildId + ", 1, " + state + ", " + updatedAt + ")");
    }

    private static void posts(Statement statement, int threadId, int... times) throws Exception {
        for (int time : times) {
            statement.execute("INSERT INTO guilds_forums_comments (thread_id, user_id, message, created_at) VALUES ("
                    + threadId + ", 1, 'Test 1', " + time + ")");
        }
    }

    private static List<Integer> ids(Connection connection, String sql, Object... parameters) throws Exception {
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) ids.add(set.getInt(1));
            }
        }
        return ids;
    }

    private static String sql(Class<?> owner, String fieldName) throws Exception {
        Field field = owner.getDeclaredField(fieldName);
        field.setAccessible(true);
        return (String) field.get(null);
    }
}
