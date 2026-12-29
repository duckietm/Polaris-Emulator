package polaris.messages.incoming.guilds.forums;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.SettingsState;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.guilds.forums.GuildForumListComposer;
import polaris.messages.outgoing.handshake.ConnectionErrorComposer;

public class GuildForumListEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildForumListEvent.class);

    // Cache for active forums list (shared across all users)
    private static volatile Set<Guild> activeForumsCache = null;
    private static volatile long activeForumsCachedAt = 0;
    private static final long ACTIVE_FORUMS_TTL = 30 * 60 * 1000; // 30 minutes

    static final String ACTIVE_FORUMS_SQL = "SELECT `guilds`.`id`, COUNT(*) AS `post_count` "
            + "FROM `guilds_forums_comments` "
            + "JOIN `guilds_forums_threads` ON `guilds_forums_threads`.`id` = `guilds_forums_comments`.`thread_id` "
            + "JOIN `guilds` ON `guilds`.`id` = `guilds_forums_threads`.`guild_id` "
            + "WHERE `guilds`.`forum` = '1' AND `guilds`.`read_forum` = 'EVERYONE' "
            + "AND `guilds_forums_threads`.`state` NOT IN (10, 20) "
            + "AND `guilds_forums_comments`.`created_at` > ? "
            + "GROUP BY `guilds`.`id` "
            + "ORDER BY `post_count` DESC, `guilds`.`id` LIMIT 100";

    static final String MY_FORUMS_SQL = "SELECT `guilds`.`id` FROM `guilds_members` "
            + "JOIN `guilds` ON `guilds`.`id` = `guilds_members`.`guild_id` "
            + "LEFT JOIN `guilds_forums_threads` ON `guilds_forums_threads`.`guild_id` = `guilds`.`id` "
            + "WHERE `guilds_members`.`user_id` = ? AND `guilds_members`.`level_id` <= 2 AND `guilds`.`forum` = '1' "
            + "GROUP BY `guilds`.`id` "
            + "ORDER BY MAX(`guilds_forums_threads`.`updated_at`) DESC, `guilds`.`id`";

    public static void invalidateActiveForumsCache() {
        activeForumsCache = null;
        activeForumsCachedAt = 0;
    }

    /** Kept for plugins: a player's own forums are read afresh for every request, so nothing is cached any more. */
    public static void invalidateMyForumsCache(int userId) {}

    @Override
    public void handle() throws Exception {
        int mode = this.packet.readInt();
        int offset = this.packet.readInt();
        this.packet.readInt();

        Set<Guild> guilds =
                switch (mode) {
                    case 0 -> publicForums(getActiveForums());

                    case 1 ->
                        publicForums(
                                Emulator.getGameEnvironment().getGuildManager().getMostViewed());

                    case 2 -> getMyForums(this.client.getUser().getUserInfo().getId());
                    default -> null;
                };

        if (guilds != null) {
            this.client.sendResponse(new GuildForumListComposer(guilds, this.client.getUser(), mode, offset));
        }
    }

    /** The list may be half an hour old: a forum closed to the public or switched off since then is left out. */
    static Set<Guild> publicForums(Set<Guild> forums) {
        return forums.stream()
                .filter(guild -> guild.hasForum() && guild.canReadForum() == SettingsState.EVERYONE)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<Guild> getActiveForums() {
        long now = System.currentTimeMillis();

        if (activeForumsCache != null && (now - activeForumsCachedAt) < ACTIVE_FORUMS_TTL) {
            return activeForumsCache;
        }

        Set<Guild> guilds = new LinkedHashSet<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(ACTIVE_FORUMS_SQL)) {
            statement.setInt(1, Emulator.getIntUnixTimestamp() - 7 * 24 * 60 * 60);
            ResultSet set = statement.executeQuery();

            while (set.next()) {
                Guild guild = Emulator.getGameEnvironment().getGuildManager().getGuild(set.getInt("id"));

                if (guild != null) {
                    guilds.add(guild);
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            this.client.sendResponse(new ConnectionErrorComposer(500));
        }

        activeForumsCache = guilds;
        activeForumsCachedAt = now;

        return guilds;
    }

    private Set<Guild> getMyForums(int userId) {
        Set<Guild> guilds = new LinkedHashSet<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(MY_FORUMS_SQL)) {
            statement.setInt(1, userId);
            ResultSet set = statement.executeQuery();

            while (set.next()) {
                Guild guild = Emulator.getGameEnvironment().getGuildManager().getGuild(set.getInt("id"));

                if (guild != null) {
                    guilds.add(guild);
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            this.client.sendResponse(new ConnectionErrorComposer(500));
        }

        return guilds;
    }
}
