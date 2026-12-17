package polaris.database.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import polaris.core.ConfigurationManager;
import polaris.database.TestDatabase;
import polaris.database.compat.LegacyBridgeDataSource;
import polaris.database.compat.LegacySqlBridge;
import polaris.database.compat.LegacySqlTranslator;
import polaris.database.indexing.DatabaseIndexAuditor;
import polaris.database.indexing.IndexAuditReport;
import polaris.database.indexing.IndexContractLoader;

/** Verifies the packaged migration chain against a real MariaDB. */
class MigrationRunnerIT {

    private static final String ITEMS_BASE_INTERACTION_REPAIR_VERSION = "20260822164532";

    /** Local builds may skip without Docker; CI must fail if its DB tests cannot run. */
    private static void requireDocker() {
        try {
            TestDatabase.sharedDataSource();
        } catch (Throwable t) {
            if ("true".equalsIgnoreCase(System.getenv("CI"))) {
                throw new AssertionError("Docker/Testcontainers is required in CI", t);
            }
            assumeTrue(false, "Docker/Testcontainers not available — skipping DB integration test: " + t.getMessage());
        }
    }

    @Test
    void freshDatabaseMigratesThroughTheCurrentPackagedVersion() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_fresh")) {
            // Empty DB -> EMPTY state.
            assertEquals(SchemaPreflight.State.EMPTY, SchemaPreflight.detect(ds));

            MigrationRunner.migrate(ds);
            assertEquals(
                    RuntimeSchemaValidator.packagedContract(),
                    RuntimeSchemaValidator.generateContract(ds),
                    "the packaged runtime contract must match the fully migrated schema — "
                            + "run 'mvn -Pupdate-runtime-schema-contract verify' in Emulator/ "
                            + "and commit the updated runtime-schema-contract.json");

            // Every table ends up on InnoDB, and the habbicon keys carry names a dump can restore.
            assertEquals(List.of(), myIsamTables(ds));
            assertEquals("fk_habbicons_collection", foreignKeyName(ds, "habbicons", "habbicon_collections"));
            assertEquals("fk_users_habbicons_habbicon", foreignKeyName(ds, "users_habbicons", "habbicons"));
            // Every text column is utf8mb4; a case-sensitive column stays case-sensitive.
            assertEquals(List.of(), nonUtf8mb4Columns(ds));
            assertEquals("utf8mb4_bin", columnCollation(ds, "rooms", "name"));
            assertRedundantIndexesAndLegacyTablesDropped(ds);

            // Base table and representative Polaris-only tables both exist.
            assertTrue(tableExists(ds, "users"), "base table users must exist");
            assertTrue(tableExists(ds, "permission_ranks"), "Polaris table permission_ranks must exist");
            assertTrue(tableExists(ds, "wired_emulator_settings"), "Polaris table wired_emulator_settings must exist");
            assertTrue(tableExists(ds, "habbo_mentions"), "current mentions schema must exist");
            assertTrue(tableExists(ds, "wheel_prizes"), "current wheel schema must exist");
            assertTrue(tableExists(ds, "users_earnings_claims"), "current earnings schema must exist");
            assertTrue(tableExists(ds, "furnidata_edit_log"), "current furnidata audit schema must exist");
            // The chain creates the old ('edit','revert') enum first; the furni editor also logs 'create'.
            assertEquals("enum('edit','revert','create')", stringValue(ds, """
                            SELECT COLUMN_TYPE
                            FROM information_schema.COLUMNS
                            WHERE TABLE_SCHEMA = DATABASE()
                              AND TABLE_NAME = 'furnidata_edit_log'
                              AND COLUMN_NAME = 'action'
                            """));
            assertTrue(tableExists(ds, "messenger_messages"), "dev messenger history schema must exist");
            assertTrue(tableExists(ds, "logs_economy"), "dev economy audit schema must exist");
            assertTrue(tableExists(ds, "logs_soundboard"), "soundboard management audit schema must exist");
            assertEquals(
                    "InnoDB",
                    tableEngine(ds, "logs_soundboard"),
                    "soundboard management and audit must share one transactional engine");

            // Polaris-added column on a shared table.
            assertTrue(
                    columnExists(ds, "users", "auth_ticket_expires_at"),
                    "Polaris column users.auth_ticket_expires_at must exist");
            assertTrue(
                    columnExists(ds, "users", "background_border_id"), "current profile background schema must exist");
            assertTrue(
                    columnExists(ds, "users", "profile_banner_id") && columnExists(ds, "users", "profile_accent_id"),
                    "profile banner and accent columns must exist");
            assertTrue(
                    columnExists(ds, "users", "profile_avatar_direction")
                            && columnExists(ds, "users", "profile_avatar_offset_x")
                            && columnExists(ds, "users", "profile_avatar_offset_y"),
                    "profile avatar pose columns must exist");
            assertTrue(
                    columnExists(ds, "users", "profile_banner_image")
                            && columnExists(ds, "users", "profile_background_image")
                            && columnExists(ds, "users", "profile_background_style")
                            && columnExists(ds, "users", "profile_images_blocked"),
                    "uploaded profile picture columns must exist");
            assertTrue(columnExists(ds, "users", "access_token_version"), "credential revocation state must exist");
            assertTrue(
                    columnExists(ds, "users_settings", "volume_soundboard"),
                    "users_settings must persist the personal Soundboard volume");
            assertEquals(80, intValue(ds, """
                            SELECT COLUMN_DEFAULT
                            FROM information_schema.COLUMNS
                            WHERE TABLE_SCHEMA = DATABASE()
                              AND TABLE_NAME = 'users_settings'
                              AND COLUMN_NAME = 'volume_soundboard'
                            """));

            // The engine conversion took effect.
            assertEquals(
                    "InnoDB", tableEngine(ds, "marketplace_items"), "marketplace_items must be InnoDB after migration");
            assertEquals(
                    "InnoDB",
                    tableEngine(ds, "users_currency"),
                    "wallet currency rows must support ledger transaction rollback");

            // The dynamic Arc permissions conversion must produce usable Polaris
            // rows, not merely empty marker tables.
            assertEquals(7, intValue(ds, "SELECT COUNT(*) FROM permission_ranks"));
            assertTrue(intValue(ds, "SELECT COUNT(*) FROM permission_definitions") >= 200);
            assertEquals(
                    1,
                    intValue(ds, "SELECT rank_7 FROM permission_definitions WHERE permission_key = 'acc_supporttool'"));
            assertEquals(1, intValue(ds, """
                            SELECT COUNT(*)
                            FROM permission_definitions
                            WHERE permission_key = 'acc_soundboard_manage'
                            """));
            assertEquals(intValue(ds, """
                            SELECT rank_7
                            FROM permission_definitions
                            WHERE permission_key = 'acc_housekeeping'
                            """), intValue(ds, """
                            SELECT rank_7
                            FROM permission_definitions
                            WHERE permission_key = 'acc_soundboard_manage'
                            """));
            assertEquals(5, intValue(ds, "SELECT COUNT(*) FROM pet_breeding"));
            assertEquals(100, intValue(ds, """
                    SELECT COUNT(*) FROM pet_breeding_races
                    WHERE pet_type IN (24, 25, 28, 29, 30)
                    """));
            assertEquals("breeding_nest", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'pet_breeding_bear'
                    """));

            // Now MANAGED, and a second migrate is a no-op (Flyway history).
            assertEquals(SchemaPreflight.State.MANAGED, SchemaPreflight.detect(ds));
            String managedStatus = MigrationRunner.status(ds);
            assertTrue(managedStatus.contains("Pending migrations: 0"));
            assertTrue(
                    managedStatus.contains("Runtime schema: compatible"),
                    "a fully migrated status must confirm the runtime contract");
            MigrationRunner.migrate(ds);
        }
    }

    @Test
    void realArcturusFixtureMigratesAndPreservesHotelData() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_arc_355")) {
            installArcturusFixture(ds);

            assertEquals(SchemaPreflight.State.RECOGNISED_EXISTING, SchemaPreflight.detect(ds));
            String status = MigrationRunner.status(ds);
            assertTrue(status.contains("Adoption: record baseline V" + MigrationRunner.BASELINE_VERSION));
            // Adoption applies every packaged migration except the skipped baseline.
            assertTrue(status.contains("Pending migrations: " + (packagedMigrationCount() - 1)));
            assertTrue(
                    !tableExists(ds, "flyway_schema_history"), "read-only status must not adopt or mutate the hotel");
            MigrationRunner.migrate(ds);

            assertEquals(SchemaPreflight.State.MANAGED, SchemaPreflight.detect(ds));
            assertTrue(tableExists(ds, "flyway_schema_history"), "adoption must create the Flyway history");
            assertTrue(tableExists(ds, "old_guilds_forums"), "unused Arc tables must be tolerated and preserved");
            assertTrue(
                    tableExists(ds, "old_guilds_forums_comments"), "unused Arc tables must be tolerated and preserved");

            // Conversion guarantees the schema Polaris requires without rewriting
            // unrelated legacy defaults, collations or storage engines.
            assertTrue(tableExists(ds, "permission_ranks"));
            assertTrue(tableExists(ds, "wired_emulator_settings"));
            assertTrue(tableExists(ds, "habbo_mentions"));
            assertTrue(tableExists(ds, "messenger_messages"));
            assertTrue(tableExists(ds, "logs_economy"));
            assertTrue(columnExists(ds, "users", "auth_ticket_expires_at"));
            assertTrue(columnExists(ds, "users", "background_border_id"));
            assertTrue(columnExists(ds, "users", "access_token_version"));
            assertEquals("InnoDB", tableEngine(ds, "marketplace_items"));
            // The fixture's MyISAM tables (items_presents among them) are all tables the emulator reads.
            assertEquals(List.of(), myIsamTables(ds));
            assertEquals("InnoDB", tableEngine(ds, "items_presents"));
            // Tables the emulator reads are on utf8mb4; the unused Arc tables keep their character set.
            assertEquals(
                    List.of(),
                    nonUtf8mb4Columns(ds).stream()
                            .filter(column -> !column.startsWith("old_guilds_forums"))
                            .toList());
            assertTrue(nonUtf8mb4Columns(ds).contains("old_guilds_forums.subject latin1"));
            assertEquals("utf8mb4_bin", columnCollation(ds, "rooms", "name"));
            assertEquals("utf8mb4_bin", columnCollation(ds, "guilds_forums_comments", "message"));
            assertRedundantIndexesAndLegacyTablesDropped(ds);
            assertEquals(7, intValue(ds, "SELECT COUNT(*) FROM permission_ranks"));
            assertTrue(intValue(ds, "SELECT COUNT(*) FROM permission_definitions") >= 200);

            // Representative operator-owned hotel data survives the conversion.
            assertEquals("Keep this hotel data", stringValue(ds, "SELECT motto FROM users WHERE id = 4242"));
            assertEquals(98765, intValue(ds, "SELECT credits FROM users WHERE id = 4242"));
            assertEquals("Existing Arcturus Room", stringValue(ds, "SELECT name FROM rooms WHERE id = 4242"));
            assertEquals("existing-item-data", stringValue(ds, "SELECT extra_data FROM items WHERE id = 4242"));
            assertEquals(777, intValue(ds, "SELECT amount FROM users_currency WHERE user_id = 4242 AND type = 5"));
            assertEquals(
                    "keep-me",
                    stringValue(ds, "SELECT value FROM emulator_settings WHERE `key` = 'fixture.operator.setting'"));
        }
    }

    @Test
    void adoptedHotelRepairsHistoricalItemsBaseMappingsOnlyOnce() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_items_base_interactions")) {
            installArcturusFixture(ds);
            try (Connection connection = ds.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("""
                        INSERT INTO items_base
                            (public_name, item_name, interaction_type, customparams)
                        VALUES
                            ('Legacy internal-name mapping', 'wf_cnd_time_more_than', 'default', ''),
                            ('wf_cnd_time_less_than', 'legacy_public_name_only', 'default', ''),
                            ('Legacy stale non-default mapping', 'wf_act_give_reward', 'stale_interaction', ''),
                            ('Legacy glowball', 'wf_glowball', 'default', ''),
                            ('Legacy badge ownership', 'wf_cnd_wearing_badge', 'default', ''),
                            ('Legacy missing badge ownership', 'wf_cnd_not_wearing_b', 'default', ''),
                            ('Legacy log effect', 'wf_act_log', 'default', ''),
                            ('Legacy time utilities', 'wf_xtra_var_time_util', 'default', ''),
                            ('Legacy invisible stack tile', 'tile_stackmagic_test', 'default', 'visible')
                        """);
            }

            MigrationRunner.migrate(ds);

            assertEquals("wf_cnd_time_more_than", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_cnd_time_more_than'
                    """));
            assertEquals("wf_cnd_time_less_than", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE public_name = 'wf_cnd_time_less_than'
                    """));
            assertEquals("wf_act_give_reward", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_act_give_reward'
                    """));
            assertEquals("glowball", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_glowball'
                    """));
            assertEquals("wf_cnd_habbo_owns_badge", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_cnd_wearing_badge'
                    """));
            assertEquals("wf_cnd_not_habbo_owns_badge", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_cnd_not_wearing_b'
                    """));
            assertEquals("wf_act_log", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_act_log'
                    """));
            assertEquals("wf_xtra_var_time_util", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_xtra_var_time_util'
                    """));
            assertEquals("is_invisible", stringValue(ds, """
                    SELECT customparams FROM items_base
                    WHERE item_name = 'tile_stackmagic_test'
                    """));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '%s' AND success = 1
                    """.formatted(ITEMS_BASE_INTERACTION_REPAIR_VERSION)));

            try (Connection connection = ds.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("""
                        UPDATE items_base SET interaction_type = 'operator_override'
                        WHERE item_name = 'wf_cnd_time_more_than'
                        """);
                statement.execute("""
                        UPDATE items_base SET customparams = 'operator_override'
                        WHERE item_name = 'tile_stackmagic_test'
                        """);
            }

            assertEquals(0, MigrationRunner.migrate(ds).migrationsExecuted);
            assertEquals("operator_override", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_cnd_time_more_than'
                    """));
            assertEquals("operator_override", stringValue(ds, """
                    SELECT customparams FROM items_base
                    WHERE item_name = 'tile_stackmagic_test'
                    """));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '%s' AND success = 1
                    """.formatted(ITEMS_BASE_INTERACTION_REPAIR_VERSION)));
        }
    }

    @Test
    void adoptedHotelRepairsItemsBaseWhenItsCollationDiffersFromTheDatabaseDefault() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_items_base_collation")) {
            installArcturusFixture(ds);
            try (Connection connection = ds.getConnection();
                    Statement statement = connection.createStatement()) {
                // Hand-converted hotels leave items_base on a collation the database
                // default does not share, which makes a bare column-to-column
                // comparison inside a repair migration an illegal mix of collations.
                statement.execute("ALTER TABLE items_base CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
                statement.execute("""
                        INSERT INTO items_base
                            (public_name, item_name, interaction_type, customparams)
                        VALUES
                            ('Legacy internal-name mapping', 'wf_cnd_time_more_than', 'default', ''),
                            ('wf_cnd_time_less_than', 'legacy_public_name_only', 'default', ''),
                            ('Legacy stale non-default mapping', 'wf_act_give_reward', 'stale_interaction', ''),
                            ('Legacy invisible stack tile', 'tile_stackmagic_test', 'default', 'visible')
                        """);
            }

            MigrationRunner.migrate(ds);

            assertEquals(
                    "utf8mb4_unicode_ci",
                    stringValue(ds, """
                            SELECT TABLE_COLLATION FROM information_schema.TABLES
                            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'items_base'
                            """),
                    "the migration must not silently rewrite the hotel's own table collation");
            assertEquals("wf_cnd_time_more_than", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_cnd_time_more_than'
                    """));
            assertEquals("wf_cnd_time_less_than", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'legacy_public_name_only'
                    """));
            assertEquals("wf_act_give_reward", stringValue(ds, """
                    SELECT interaction_type FROM items_base
                    WHERE item_name = 'wf_act_give_reward'
                    """));
            assertEquals("is_invisible", stringValue(ds, """
                    SELECT customparams FROM items_base
                    WHERE item_name = 'tile_stackmagic_test'
                    """));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '%s' AND success = 1
                    """.formatted(ITEMS_BASE_INTERACTION_REPAIR_VERSION)));
        }
    }

    @Test
    void customDevMigrationHistoryIsAdoptedWithoutOverwritingCanonicalPermissions() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_existing_permissions")) {
            Flyway.configure()
                    .dataSource(ds)
                    .locations(MigrationRunner.MIGRATION_LOCATION)
                    .target("20260528020000")
                    .placeholderReplacement(false)
                    .load()
                    .migrate();

            int existingFrankResponses;
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("UPDATE permission_ranks SET rank_name = 'Custom Member' WHERE id = 1");
                s.execute("""
                        INSERT INTO permission_definitions
                            (permission_key, max_value, comment, rank_1)
                        VALUES ('custom_operator_permission', 1, 'keep this canonical definition', 1)
                        """);
                s.execute("""
                        UPDATE wired_emulator_settings
                        SET value = '321'
                        WHERE `key` = 'wired.engine.maxStepsPerStack'
                        """);
                s.execute("""
                        INSERT INTO emulator_settings (`key`, `value`)
                        VALUES ('websockets.whitelist', 'legacy-host.example')
                        ON DUPLICATE KEY UPDATE `value` = VALUES(`value`)
                        """);
                s.execute("""
                        INSERT INTO emulator_settings (`key`, `value`)
                        VALUES ('ws.whitelist', 'operator-host.example')
                        ON DUPLICATE KEY UPDATE `value` = VALUES(`value`)
                        """);
                s.execute("""
                        INSERT INTO pet_actions (pet_type, pet_name, offspring_type)
                        VALUES (99, 'Plugin Pet', 123)
                        """);
                s.execute("""
                        INSERT INTO pet_breeding_races (pet_type, rarity_level, breed)
                        VALUES (99, 9, 999)
                        """);
                existingFrankResponses =
                        intValue(ds, "SELECT COUNT(*) FROM bot_chat_responses WHERE bot_type = 'frank'");
                s.execute("DROP TABLE flyway_schema_history");
                s.execute("""
                        CREATE TABLE schema_migrations (
                            version INT NOT NULL PRIMARY KEY,
                            description VARCHAR(255) NOT NULL,
                            applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);
                s.execute("""
                        INSERT INTO schema_migrations (version, description)
                        VALUES (27, 'custom dev runner baseline')
                        """);
            }

            assertEquals(SchemaPreflight.State.RECOGNISED_EXISTING, SchemaPreflight.detect(ds));
            MigrationRunner.migrate(ds);

            assertEquals("Custom Member", stringValue(ds, "SELECT rank_name FROM permission_ranks WHERE id = 1"));
            assertEquals("keep this canonical definition", stringValue(ds, """
                            SELECT comment FROM permission_definitions
                            WHERE permission_key = 'custom_operator_permission'
                            """));
            assertEquals(1, intValue(ds, """
                    SELECT rank_1 FROM permission_definitions
                    WHERE permission_key = 'custom_operator_permission'
                    """));
            assertEquals("321", stringValue(ds, """
                    SELECT value FROM wired_emulator_settings
                    WHERE `key` = 'wired.engine.maxStepsPerStack'
                    """));
            assertEquals("operator-host.example", stringValue(ds, """
                    SELECT value FROM emulator_settings
                    WHERE `key` = 'ws.whitelist'
                    """));
            assertEquals(
                    existingFrankResponses,
                    intValue(ds, "SELECT COUNT(*) FROM bot_chat_responses WHERE bot_type = 'frank'"));
            assertEquals(123, intValue(ds, "SELECT offspring_type FROM pet_actions WHERE pet_type = 99"));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM pet_breeding_races
                    WHERE pet_type = 99 AND rarity_level = 9 AND breed = 999
                    """));
            assertTrue(
                    tableExists(ds, "schema_migrations"),
                    "the prior custom runner history must remain harmless and untouched");
        }
    }

    @Test
    void legacyPasswordResetShapeIsRepairedWithoutRedundantIndexes() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_password_resets")) {
            installArcturusFixture(ds);
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("""
                        CREATE TABLE password_resets (
                            email VARCHAR(255) NOT NULL,
                            token VARCHAR(128) NOT NULL,
                            expires_at TIMESTAMP NOT NULL,
                            UNIQUE KEY legacy_password_resets_token (token)
                        ) ENGINE=InnoDB
                        """);
                s.execute("""
                        INSERT INTO password_resets (email, token, expires_at)
                        VALUES ('legacy@example.test', 'keep-this-token', CURRENT_TIMESTAMP)
                        """);
            }

            MigrationRunner.migrate(ds);

            assertTrue(columnExists(ds, "password_resets", "user_id"));
            assertTrue(columnExists(ds, "password_resets", "created_ip"));
            assertEquals(1, intValue(ds, "SELECT COUNT(*) FROM password_resets"));
            assertEquals("keep-this-token", stringValue(ds, "SELECT token FROM password_resets"));
            assertEquals(1, singleColumnUniqueKeyCount(ds, "password_resets", "user_id"));
            assertEquals(1, singleColumnUniqueKeyCount(ds, "password_resets", "token"));

            MigrationRunner.migrate(ds);
            assertEquals(1, singleColumnUniqueKeyCount(ds, "password_resets", "user_id"));
            assertEquals(1, singleColumnUniqueKeyCount(ds, "password_resets", "token"));
        }
    }

    @Test
    void writeToLogsBoxesKeepTheirLevelUnderTheAirNumbers() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_wired_log_levels")) {
            String before = MigrationRunner.BASELINE_VERSION;
            for (SchemaEvidence.Migration migration : SchemaEvidence.packaged(MigrationRunner.flyway(ds))) {
                String version = migration.version();
                if (version.compareTo("20261020130000") < 0 && version.compareTo(before) > 0) before = version;
            }
            Flyway.configure()
                    .dataSource(ds)
                    .locations(MigrationRunner.MIGRATION_LOCATION)
                    .target(before)
                    .placeholderReplacement(false)
                    .load()
                    .migrate();

            try (Connection connection = ds.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("""
                        INSERT INTO items_base (id, sprite_id, public_name, item_name, interaction_type)
                        VALUES (1900000201, 1900000201, 'Log', 'wf_act_log', 'wf_act_log'),
                               (1900000202, 1900000202, 'Neg log', 'wf_act_neg_log', 'wf_act_neg_log'),
                               (1900000203, 1900000203, 'Other', 'wf_act_other', 'wf_act_show_message')
                        """);
                // Old numbers: 0 debug, 1 info, 2 warning, 3 error.
                statement.execute("""
                        INSERT INTO items (id, user_id, room_id, item_id, wired_data) VALUES
                        (1900000301, 1, 0, 1900000201,
                            '{"message":"a \\\\"logLevel\\\\":0 b","delay":0,"userSource":0,"logLevel":0}'),
                        (1900000302, 1, 0, 1900000201, '{"message":"i","delay":2,"userSource":0,"logLevel":1}'),
                        (1900000303, 1, 0, 1900000202, '{"message":"w","delay":0,"userSource":0,"logLevel":2}'),
                        (1900000304, 1, 0, 1900000201, '{"message":"e","delay":0,"userSource":0,"logLevel":3}'),
                        (1900000305, 1, 0, 1900000201, '{"message":"old","delay":0,"userSource":0}'),
                        (1900000306, 1, 0, 1900000201, '0\tlegacy tab'),
                        (1900000307, 1, 0, 1900000203, '{"logLevel":0}')
                        """);
            }

            MigrationRunner.migrate(ds);

            assertEquals(
                    "{\"message\":\"a \\\"logLevel\\\":0 b\",\"delay\":0,\"userSource\":0,\"logLevel\":3}",
                    stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000301"));
            assertEquals(
                    "{\"message\":\"i\",\"delay\":2,\"userSource\":0,\"logLevel\":0}",
                    stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000302"));
            assertEquals(
                    "{\"message\":\"w\",\"delay\":0,\"userSource\":0,\"logLevel\":1}",
                    stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000303"));
            assertEquals(
                    "{\"message\":\"e\",\"delay\":0,\"userSource\":0,\"logLevel\":2}",
                    stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000304"));
            assertEquals(
                    "{\"message\":\"old\",\"delay\":0,\"userSource\":0}",
                    stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000305"));
            assertEquals("0\tlegacy tab", stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000306"));
            assertEquals("{\"logLevel\":0}", stringValue(ds, "SELECT wired_data FROM items WHERE id = 1900000307"));
        }
    }

    @Test
    void soundboardMigrationPreservesPreexistingPermissionAssignments() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_existing_soundboard_permission")) {
            Flyway.configure()
                    .dataSource(ds)
                    .locations(MigrationRunner.MIGRATION_LOCATION)
                    .target("20260721090000")
                    .placeholderReplacement(false)
                    .load()
                    .migrate();

            try (Connection connection = ds.getConnection();
                    Statement statement = connection.createStatement()) {
                statement.execute("""
                        ALTER TABLE permissions
                        ADD COLUMN acc_soundboard_manage ENUM('0','1') NOT NULL DEFAULT '0'
                        """);
                statement.execute("UPDATE permissions SET acc_soundboard_manage = '1' WHERE id = 1");
                statement.execute("UPDATE permissions SET acc_soundboard_manage = '0' WHERE id = 7");
                statement.execute("""
                        INSERT INTO permission_definitions
                            (permission_key, max_value, comment, rank_1, rank_7)
                        VALUES
                            ('acc_soundboard_manage', 1, 'operator-owned assignment', 1, 0)
                        """);
            }

            MigrationRunner.migrate(ds);

            assertEquals(1, intValue(ds, """
                    SELECT rank_1 FROM permission_definitions
                    WHERE permission_key = 'acc_soundboard_manage'
                    """));
            assertEquals(0, intValue(ds, """
                    SELECT rank_7 FROM permission_definitions
                    WHERE permission_key = 'acc_soundboard_manage'
                    """));
            assertEquals("1", stringValue(ds, "SELECT acc_soundboard_manage FROM permissions WHERE id = 1"));
            assertEquals("0", stringValue(ds, "SELECT acc_soundboard_manage FROM permissions WHERE id = 7"));
        }
    }

    @Test
    void runtimeValidationToleratesExtensionsAndRejectsCriticalDrift() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_runtime_contract")) {
            MigrationRunner.migrate(ds);
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("CREATE TABLE plugin_extension (id INT PRIMARY KEY, custom_value TEXT)");
            }

            MigrationRunner.migrate(ds);
            assertTrue(tableExists(ds, "plugin_extension"));

            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("DROP TABLE messenger_offline");
            }
            MigrationException error = assertThrows(MigrationException.class, () -> MigrationRunner.migrate(ds));
            assertTrue(error.getMessage().contains("missing table messenger_offline"));

            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("""
                        CREATE TABLE messenger_offline (
                            id INT, message TEXT, sended_on INT, user_from_id INT, user_id INT
                        )
                        """);
                s.execute("ALTER TABLE messenger_offline DROP COLUMN message");
            }
            error = assertThrows(MigrationException.class, () -> MigrationRunner.migrate(ds));
            assertTrue(error.getMessage().contains("missing column messenger_offline.message"));

            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("ALTER TABLE messenger_offline ADD COLUMN message TEXT");
                s.execute("ALTER TABLE password_resets DROP INDEX idx_token");
            }
            error = assertThrows(MigrationException.class, () -> MigrationRunner.migrate(ds));
            assertTrue(error.getMessage().contains("missing unique key password_resets(token)"));

            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("ALTER TABLE password_resets ADD UNIQUE INDEX restored_token (token)");
                s.execute("""
                        ALTER TABLE password_resets
                        MODIFY COLUMN created_ip VARCHAR(16) NOT NULL DEFAULT ''
                        """);
            }
            error = assertThrows(MigrationException.class, () -> MigrationRunner.migrate(ds));
            assertTrue(error.getMessage().contains("password_resets.created_ip has length 16; expected at least 45"));
        }
    }

    @Test
    void unknownNonEmptyDatabaseIsRefusedWithoutMutation() throws Exception {
        requireDocker();
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_unknown")) {
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("CREATE TABLE `something_unrelated` (`id` INT PRIMARY KEY)");
            }
            assertEquals(SchemaPreflight.State.UNKNOWN, SchemaPreflight.detect(ds));

            try {
                MigrationRunner.migrate(ds);
                org.junit.jupiter.api.Assertions.fail("expected refusal");
            } catch (MigrationException _) {
                // no flyway history was created
                assertTrue(!tableExists(ds, "flyway_schema_history"), "unknown DB must not be touched");
            }
        }
    }

    @Test
    void startupMigrationsBypassTheLegacySqlBridge() throws Exception {
        requireDocker();
        try (HikariDataSource database = TestDatabase.freshDatabase("mig_raw_datasource")) {
            AtomicInteger translatedStatements = new AtomicInteger();
            LegacySqlBridge bridge = new LegacySqlBridge();
            bridge.registerTranslator(new LegacySqlTranslator() {
                @Override
                public boolean appliesTo(String lowerCaseSql) {
                    return true;
                }

                @Override
                public String translate(String sql, polaris.database.compat.TranslationContext context) {
                    translatedStatements.incrementAndGet();
                    return sql;
                }
            });

            HikariConfig runtimeConfig = new HikariConfig();
            runtimeConfig.setJdbcUrl(database.getJdbcUrl());
            runtimeConfig.setUsername(database.getUsername());
            runtimeConfig.setPassword(database.getPassword());
            runtimeConfig.setMaximumPoolSize(2);
            runtimeConfig.setPoolName("polaris-it-legacy-wrapper");

            Path configFile = Files.createTempFile("polaris-migration", ".ini");
            Files.writeString(configFile, "db.migrate.on_startup=true\n", StandardCharsets.UTF_8);
            try (LegacyBridgeDataSource runtime = new LegacyBridgeDataSource(runtimeConfig, bridge)) {
                MigrationRunner.runAtStartup(runtime, new ConfigurationManager(configFile.toString()));
            } finally {
                Files.deleteIfExists(configFile);
            }

            assertEquals(0, translatedStatements.get(), "Flyway SQL must never be offered to the legacy plugin bridge");
            assertEquals(SchemaPreflight.State.MANAGED, SchemaPreflight.detect(database));
        }
    }

    @Test
    void hotelWhoseSchemaIsAheadOfItsHistoryIsAdoptedAtTheMigrationsItAlreadyCarries() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_schema_ahead")) {
            // A hotel migrated by an earlier build, restored from a dump taken without the
            // Flyway history: every object up to the habbicon catalog exists, nothing records it.
            Flyway.configure()
                    .dataSource(ds)
                    .locations(MigrationRunner.MIGRATION_LOCATION)
                    .target("20260916180000")
                    .placeholderReplacement(false)
                    .load()
                    .migrate();
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("DROP TABLE flyway_schema_history");
            }

            assertEquals(SchemaPreflight.State.RECOGNISED_EXISTING, SchemaPreflight.detect(ds));
            String status = MigrationRunner.status(ds);
            // The last migration up to the target that leaves tables or columns behind is the
            // talent reward column; the habbicon catalog migration after it only writes rows, so
            // it cannot be proven applied and runs again (it is written to be re-runnable), as
            // does everything packaged after it.
            List<String> pending = packagedVersionsAbove(ds, "20260911160100");
            assertTrue(status.contains("Adoption: record baseline V20260911160100"), status);
            assertTrue(status.contains("recorded as applied without running"), status);
            assertTrue(status.contains("  = V20260802090000"), status);
            assertTrue(status.contains("Pending migrations: " + pending.size() + "\n"), status);
            assertTrue(status.contains("  - V20260916180000"), status);
            for (String version : pending) {
                assertTrue(status.contains("  - V" + version), status);
            }

            // Re-creating catalog_id_sequences and friends would fail; adoption must skip them.
            MigrationRunner.migrate(ds);

            assertEquals(SchemaPreflight.State.MANAGED, SchemaPreflight.detect(ds));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '20260911160100' AND type = 'BASELINE'
                    """));
            assertEquals(0, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '20260802090000'
                    """));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '20260916180000' AND success = 1
                    """));
            assertTrue(MigrationRunner.status(ds).contains("Pending migrations: 0"));
            // The re-run habbicon catalog migration must not have doubled its page or offers.
            assertEquals(1, intValue(ds, "SELECT COUNT(*) FROM catalog_pages WHERE caption_save = 'habbicons'"));
            assertEquals(
                    intValue(ds, "SELECT COUNT(*) FROM habbicons WHERE cost_credits > 0 OR cost_points > 0"),
                    intValue(ds, "SELECT COUNT(*) FROM catalog_items WHERE habbicon_id > 0"));
        }
    }

    @Test
    void truncatedHistoryIsAdoptedInsteadOfReplayingTheBaseDatabase() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_truncated_history")) {
            MigrationRunner.migrate(ds);
            int users = intValue(ds, "SELECT COUNT(*) FROM users");
            // TRUNCATE keeps the table but drops every row; Flyway would otherwise treat the
            // hotel as managed with nothing applied and re-run the base database over it.
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("TRUNCATE TABLE flyway_schema_history");
            }

            assertEquals(SchemaPreflight.State.RECOGNISED_EXISTING, SchemaPreflight.detect(ds));
            MigrationRunner.migrate(ds);

            assertEquals(SchemaPreflight.State.MANAGED, SchemaPreflight.detect(ds));
            assertEquals(1, intValue(ds, "SELECT COUNT(*) FROM flyway_schema_history WHERE type = 'BASELINE'"));
            assertEquals(0, intValue(ds, "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0"));
            assertEquals(users, intValue(ds, "SELECT COUNT(*) FROM users"));
            assertTrue(MigrationRunner.status(ds).contains("Pending migrations: 0"));
        }
    }

    @Test
    void droppedTableIsRestoredWithoutReplayingTheMigrationsAfterIt() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_dropped_table")) {
            MigrationRunner.migrate(ds);
            int sounds = intValue(ds, "SELECT COUNT(*) FROM soundboard_sounds");
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("SET FOREIGN_KEY_CHECKS = 0");
                s.execute("DROP TABLE soundboard_sounds");
                s.execute("TRUNCATE TABLE flyway_schema_history");
            }

            String status = MigrationRunner.status(ds);
            assertTrue(status.contains("Missing from the schema, run again to restore it: "), status);
            // Replaying everything after the soundboard migration would stop on objects that exist
            // (catalog_id_sequences); only the migrations that build or fill soundboard_sounds run.
            MigrationRunner.migrate(ds);

            assertEquals(0, intValue(ds, "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0"));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
                    AND TABLE_NAME = 'soundboard_sounds' AND COLUMN_NAME = 'cooldown_seconds'
                    """));
            assertEquals(sounds, intValue(ds, "SELECT COUNT(*) FROM soundboard_sounds"));
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '20260802090000' AND execution_time = 0
                    """));
            assertTrue(MigrationRunner.status(ds).contains("Pending migrations: 0"));
        }
    }

    @Test
    void emptyHistoryOnAnEmptyDatabaseRunsTheFullChain() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_empty_history_only")) {
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("CREATE TABLE flyway_schema_history (installed_rank INT NOT NULL PRIMARY KEY)");
            }

            assertEquals(SchemaPreflight.State.EMPTY, SchemaPreflight.detect(ds));
        }
    }

    @Test
    void managedHistoryBehindTheSchemaIsReconciledInsteadOfReplayed() throws Exception {
        requireDocker();

        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_reconcile")) {
            MigrationRunner.migrate(ds);
            // Lose the history rows for everything after the catalog drafts, as a partial
            // restore or a hand-edited history would.
            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("DELETE FROM flyway_schema_history WHERE version > '20260802090000'");
            }
            assertEquals(SchemaPreflight.State.MANAGED, SchemaPreflight.detect(ds));
            assertTrue(intValue(ds, "SELECT COUNT(*) FROM flyway_schema_history") > 1);

            // Pending migrations are a report, not a validation failure.
            String status = MigrationRunner.status(ds);
            assertTrue(status.contains("--migrations=reconcile"), status);
            assertTrue(status.contains("  = V20260911160100"), status);

            String report = MigrationRunner.reconcile(ds);
            assertTrue(report.contains("Recorded as applied without running: V20260911150000"), report);
            assertTrue(report.contains("Recorded as applied without running: V20260911160100"), report);

            // Every reconciled row carries the packaged checksum, so validation passes. Only
            // the data-only migrations after the last one that leaves objects behind stay
            // pending and are replayed by a normal start.
            List<String> trailing = packagedVersionsAbove(ds, lastEvidenceBearingVersion(ds));
            status = MigrationRunner.status(ds);
            assertTrue(status.contains("Pending migrations: " + trailing.size() + "\n"), status);
            for (String version : trailing) {
                assertTrue(status.contains("  - V" + version), status);
            }
            assertTrue(!status.contains("  - V20260916180000"), status);
            assertEquals(0, intValue(ds, "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0"));
            MigrationRunner.migrate(ds);
            assertEquals(1, intValue(ds, """
                    SELECT COUNT(*) FROM flyway_schema_history WHERE version = '20260916180000'
                    """));
            assertTrue(MigrationRunner.status(ds).contains("Pending migrations: 0"));
            assertEquals(1, intValue(ds, "SELECT COUNT(*) FROM catalog_pages WHERE caption_save = 'habbicons'"));
        }
    }

    private static boolean tableExists(HikariDataSource ds, String table) throws Exception {
        try (Connection c = ds.getConnection();
                var st = c.prepareStatement(
                        "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=?")) {
            st.setString(1, table);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean columnExists(HikariDataSource ds, String table, String column) throws Exception {
        try (Connection c = ds.getConnection();
                var st = c.prepareStatement(
                        "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=? AND COLUMN_NAME=?")) {
            st.setString(1, table);
            st.setString(2, column);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /** Indexes covered by another index are gone, the query index contract is still covered. */
    private static void assertRedundantIndexesAndLegacyTablesDropped(HikariDataSource ds) throws Exception {
        try (Connection c = ds.getConnection()) {
            IndexAuditReport report = new DatabaseIndexAuditor(
                            c, IndexContractLoader.load(MigrationRunnerIT.class.getClassLoader()))
                    .audit();
            assertTrue(report.isComplete(), () -> "Missing indexes: " + report.missingRequirements());
        }
        assertEquals(null, stringValue(ds, """
                        SELECT GROUP_CONCAT(DISTINCT CONCAT(TABLE_NAME, '.', INDEX_NAME))
                        FROM information_schema.STATISTICS
                        WHERE TABLE_SCHEMA = DATABASE()
                          AND (TABLE_NAME, INDEX_NAME) IN (
                              ('items', 'user_id'), ('rooms', 'name'),
                              ('catalog_items', 'id'), ('chatlogs_private', 'user_from_id'),
                              ('messenger_friendships', 'user_one_id'), ('users_achievements', 'user_id'))
                        """));
        assertTrue(indexOnColumnsExists(ds, "items", "user_id,room_id"), "the covering index must stay");
        for (String table : List.of("groups_items", "pet_foods", "pet_drinks", "room_trax_playlist")) {
            assertTrue(!tableExists(ds, table), table + " must be dropped");
        }
    }

    private static boolean indexOnColumnsExists(HikariDataSource ds, String table, String columns) throws Exception {
        try (Connection c = ds.getConnection();
                var st =
                        c.prepareStatement("SELECT 1 FROM (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) cols "
                                + "FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=? "
                                + "GROUP BY INDEX_NAME) x WHERE x.cols = ?")) {
            st.setString(1, table);
            st.setString(2, columns);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static List<String> myIsamTables(HikariDataSource ds) throws Exception {
        List<String> tables = new ArrayList<>();
        try (Connection c = ds.getConnection();
                Statement st = c.createStatement();
                ResultSet rs = st.executeQuery(
                        "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND ENGINE='MyISAM' ORDER BY 1")) {
            while (rs.next()) {
                tables.add(rs.getString(1));
            }
        }
        return tables;
    }

    private static List<String> nonUtf8mb4Columns(HikariDataSource ds) throws Exception {
        List<String> columns = new ArrayList<>();
        try (Connection c = ds.getConnection();
                Statement st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT CONCAT(TABLE_NAME, '.', COLUMN_NAME, ' ', CHARACTER_SET_NAME) "
                        + "FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() "
                        + "AND CHARACTER_SET_NAME IS NOT NULL AND CHARACTER_SET_NAME <> 'utf8mb4' ORDER BY 1")) {
            while (rs.next()) {
                columns.add(rs.getString(1));
            }
        }
        return columns;
    }

    private static String columnCollation(HikariDataSource ds, String table, String column) throws Exception {
        try (Connection c = ds.getConnection();
                var st = c.prepareStatement("SELECT COLLATION_NAME FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=? AND COLUMN_NAME=?")) {
            st.setString(1, table);
            st.setString(2, column);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static String foreignKeyName(HikariDataSource ds, String table, String referencedTable) throws Exception {
        try (Connection c = ds.getConnection();
                var st = c.prepareStatement("SELECT CONSTRAINT_NAME FROM information_schema.REFERENTIAL_CONSTRAINTS "
                        + "WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME=? AND REFERENCED_TABLE_NAME=?")) {
            st.setString(1, table);
            st.setString(2, referencedTable);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static String tableEngine(HikariDataSource ds, String table) throws Exception {
        try (Connection c = ds.getConnection();
                var st = c.prepareStatement(
                        "SELECT ENGINE FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=?")) {
            st.setString(1, table);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static int singleColumnUniqueKeyCount(HikariDataSource ds, String table, String column) throws Exception {
        try (Connection c = ds.getConnection();
                var st = c.prepareStatement("""
                     SELECT COUNT(*)
                     FROM (
                         SELECT INDEX_NAME
                         FROM information_schema.STATISTICS
                         WHERE TABLE_SCHEMA = DATABASE()
                           AND TABLE_NAME = ?
                           AND NON_UNIQUE = 0
                         GROUP BY INDEX_NAME
                         HAVING COUNT(*) = 1
                            AND MAX(CASE WHEN SEQ_IN_INDEX = 1 AND COLUMN_NAME = ? THEN 1 ELSE 0 END) = 1
                     ) AS matching_unique_keys
                     """)) {
            st.setString(1, table);
            st.setString(2, column);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Counts the packaged SQL and Java migrations from the source tree. */
    private static long packagedMigrationCount() throws Exception {
        long count = 0;
        for (Path directory :
                List.of(Path.of("src/main/resources/db/migration"), Path.of("src/main/java/db/migration"))) {
            try (var files = Files.list(directory)) {
                count += files.filter(p -> p.getFileName().toString().matches("V\\d{14}__\\w+\\.(sql|java)"))
                        .count();
            }
        }
        return count;
    }

    /** The packaged migration versions above {@code version}, in order; what stays pending past it. */
    private static List<String> packagedVersionsAbove(HikariDataSource ds, String version) {
        List<String> above = new ArrayList<>();
        for (SchemaEvidence.Migration migration : SchemaEvidence.packaged(MigrationRunner.flyway(ds))) {
            if (migration.version().compareTo(version) > 0) above.add(migration.version());
        }
        return above;
    }

    /** The last packaged migration that creates a table or column the schema can be checked for. */
    private static String lastEvidenceBearingVersion(HikariDataSource ds) {
        String last = MigrationRunner.BASELINE_VERSION;
        for (SchemaEvidence.Migration migration : SchemaEvidence.packaged(MigrationRunner.flyway(ds))) {
            if (migration.hasEvidence()) last = migration.version();
        }
        return last;
    }

    @Test
    void furnidataEditLogCreateActionMigrationOnlyChangesTheKnownOldShape() throws Exception {
        requireDocker();
        String migration = "db/migration/V20261129102842__furnidata_edit_log_create_action.sql";
        String actionType = """
                SELECT COLUMN_TYPE
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'furnidata_edit_log'
                  AND COLUMN_NAME = 'action'
                """;
        try (HikariDataSource ds = TestDatabase.freshDatabase("mig_furnidata_log")) {
            // Absent table: nothing to do, no failure.
            executeSqlResource(ds, migration);
            assertEquals(null, stringValue(ds, actionType));

            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("CREATE TABLE furnidata_edit_log (id int NOT NULL AUTO_INCREMENT PRIMARY KEY,"
                        + " action enum('edit','revert') NOT NULL DEFAULT 'edit')");
            }
            executeSqlResource(ds, migration);
            assertEquals("enum('edit','revert','create')", stringValue(ds, actionType));
            executeSqlResource(ds, migration); // rerun-safe
            assertEquals("enum('edit','revert','create')", stringValue(ds, actionType));

            try (Connection c = ds.getConnection();
                    Statement s = c.createStatement()) {
                s.execute("ALTER TABLE furnidata_edit_log MODIFY action enum('edit') NOT NULL DEFAULT 'edit'");
            }
            executeSqlResource(ds, migration); // unexpected shape: left alone, no failure
            assertEquals("enum('edit')", stringValue(ds, actionType));
        }
    }

    private static void installArcturusFixture(HikariDataSource ds) throws Exception {
        executeSqlResource(ds, "db/fixture/arcturus_ms_3_5_5_schema.sql");
        executeSqlResource(ds, "db/fixture/arcturus_ms_3_5_5_running_hotel.sql");
    }

    private static void executeSqlResource(HikariDataSource ds, String resource) throws Exception {
        InputStream input = MigrationRunnerIT.class.getClassLoader().getResourceAsStream(resource);
        if (input == null) {
            throw new IllegalStateException("Missing SQL fixture resource: " + resource);
        }

        StringBuilder sql = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.stripLeading().startsWith("--")) {
                    sql.append(line).append('\n');
                }
            }
        }

        try (Connection c = ds.getConnection();
                Statement s = c.createStatement()) {
            for (String statement : splitSqlStatements(sql.toString())) {
                if (!statement.isBlank()) {
                    s.execute(statement);
                }
            }
        }
    }

    private static List<String> splitSqlStatements(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder statement = new StringBuilder();
        char quote = 0;

        for (int i = 0; i < sql.length(); i++) {
            char current = sql.charAt(i);
            statement.append(current);

            if (quote != 0) {
                if (current == '\\' && i + 1 < sql.length()) {
                    statement.append(sql.charAt(++i));
                } else if (current == quote) {
                    if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                        statement.append(sql.charAt(++i));
                    } else {
                        quote = 0;
                    }
                }
            } else if (current == '\'' || current == '"' || current == '`') {
                quote = current;
            } else if (current == ';') {
                statements.add(statement.substring(0, statement.length() - 1));
                statement.setLength(0);
            }
        }

        if (!statement.isEmpty()) {
            statements.add(statement.toString());
        }
        return statements;
    }

    private static String stringValue(HikariDataSource ds, String query) throws Exception {
        try (Connection c = ds.getConnection();
                Statement s = c.createStatement();
                ResultSet rs = s.executeQuery(query)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    private static int intValue(HikariDataSource ds, String query) throws Exception {
        try (Connection c = ds.getConnection();
                Statement s = c.createStatement();
                ResultSet rs = s.executeQuery(query)) {
            return rs.next() ? rs.getInt(1) : Integer.MIN_VALUE;
        }
    }
}
