-- Drops indexes whose columns are already the leading columns of another index on the same table: every
-- query that could use the dropped index uses the other one, while each insert and update no longer has to
-- maintain a second copy. An index is dropped only when it exists with exactly the listed columns and a
-- different index still covers them: a longer index, or for an equal column list a unique index or the
-- primary key. A non-unique index is never dropped in favour of another non-unique index with the same
-- columns, so of two duplicates neither goes. Primary keys are never dropped. An operator or plugin index
-- with another name or other columns is left alone. The query index contract stays covered.

-- bans.idx_bans_user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'bans'
          AND INDEX_NAME = 'idx_bans_user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'bans'
              AND INDEX_NAME = 'idx_bans_user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'bans'
              AND INDEX_NAME <> 'idx_bans_user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `bans` DROP INDEX `idx_bans_user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- calendar_rewards_claimed.idx_calendar_claims_user_campaign_day (user_id,campaign_id,day)
SET @polaris_drop_cols := 'user_id,campaign_id,day';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'calendar_rewards_claimed'
          AND INDEX_NAME = 'idx_calendar_claims_user_campaign_day'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'calendar_rewards_claimed'
              AND INDEX_NAME = 'idx_calendar_claims_user_campaign_day')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'calendar_rewards_claimed'
              AND INDEX_NAME <> 'idx_calendar_claims_user_campaign_day'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `calendar_rewards_claimed` DROP INDEX `idx_calendar_claims_user_campaign_day`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- camera_web.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'camera_web'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'camera_web'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'camera_web'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `camera_web` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- catalog_items.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'catalog_items'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'catalog_items'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'catalog_items'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `catalog_items` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- catalog_pages.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'catalog_pages'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'catalog_pages'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'catalog_pages'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `catalog_pages` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- chatlogs_private.user_from_id (user_from_id)
SET @polaris_drop_cols := 'user_from_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'chatlogs_private'
          AND INDEX_NAME = 'user_from_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'chatlogs_private'
              AND INDEX_NAME = 'user_from_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'chatlogs_private'
              AND INDEX_NAME <> 'user_from_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `chatlogs_private` DROP INDEX `user_from_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- commandlogs.user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'commandlogs'
          AND INDEX_NAME = 'user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'commandlogs'
              AND INDEX_NAME = 'user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'commandlogs'
              AND INDEX_NAME <> 'user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `commandlogs` DROP INDEX `user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- crafting_recipes.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'crafting_recipes'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'crafting_recipes'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'crafting_recipes'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `crafting_recipes` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- guilds.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'guilds'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `guilds` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- guilds_forums_comments.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'guilds_forums_comments'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds_forums_comments'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds_forums_comments'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `guilds_forums_comments` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- guilds_members.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'guilds_members'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds_members'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds_members'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `guilds_members` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- guilds_members.user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'guilds_members'
          AND INDEX_NAME = 'user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds_members'
              AND INDEX_NAME = 'user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'guilds_members'
              AND INDEX_NAME <> 'user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `guilds_members` DROP INDEX `user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- items.user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'items'
          AND INDEX_NAME = 'user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'items'
              AND INDEX_NAME = 'user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'items'
              AND INDEX_NAME <> 'user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `items` DROP INDEX `user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- items_crackable.id (item_id)
SET @polaris_drop_cols := 'item_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'items_crackable'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'items_crackable'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'items_crackable'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `items_crackable` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- items_highscore_data.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'items_highscore_data'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'items_highscore_data'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'items_highscore_data'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `items_highscore_data` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- marketplace_items.status (state)
SET @polaris_drop_cols := 'state';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'marketplace_items'
          AND INDEX_NAME = 'status'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'marketplace_items'
              AND INDEX_NAME = 'status')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'marketplace_items'
              AND INDEX_NAME <> 'status'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `marketplace_items` DROP INDEX `status`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- messenger_friendrequests.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'messenger_friendrequests'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendrequests'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendrequests'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `messenger_friendrequests` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- messenger_friendrequests.users (user_to_id,user_from_id)
SET @polaris_drop_cols := 'user_to_id,user_from_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'messenger_friendrequests'
          AND INDEX_NAME = 'users'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendrequests'
              AND INDEX_NAME = 'users')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendrequests'
              AND INDEX_NAME <> 'users'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `messenger_friendrequests` DROP INDEX `users`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- messenger_friendships.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'messenger_friendships'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendships'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendships'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `messenger_friendships` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- messenger_friendships.userdata (user_one_id,user_two_id)
SET @polaris_drop_cols := 'user_one_id,user_two_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'messenger_friendships'
          AND INDEX_NAME = 'userdata'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendships'
              AND INDEX_NAME = 'userdata')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendships'
              AND INDEX_NAME <> 'userdata'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `messenger_friendships` DROP INDEX `userdata`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- messenger_friendships.user_one_id (user_one_id)
SET @polaris_drop_cols := 'user_one_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'messenger_friendships'
          AND INDEX_NAME = 'user_one_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendships'
              AND INDEX_NAME = 'user_one_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'messenger_friendships'
              AND INDEX_NAME <> 'user_one_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `messenger_friendships` DROP INDEX `user_one_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- rooms.name (name)
SET @polaris_drop_cols := 'name';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'rooms'
          AND INDEX_NAME = 'name'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'rooms'
              AND INDEX_NAME = 'name')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'rooms'
              AND INDEX_NAME <> 'name'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `rooms` DROP INDEX `name`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- rooms.users (users)
SET @polaris_drop_cols := 'users';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'rooms'
          AND INDEX_NAME = 'users'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'rooms'
              AND INDEX_NAME = 'users')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'rooms'
              AND INDEX_NAME <> 'users'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `rooms` DROP INDEX `users`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- room_bans.idx_room_bans_room_id (room_id)
SET @polaris_drop_cols := 'room_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_bans'
          AND INDEX_NAME = 'idx_room_bans_room_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_bans'
              AND INDEX_NAME = 'idx_room_bans_room_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_bans'
              AND INDEX_NAME <> 'idx_room_bans_room_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `room_bans` DROP INDEX `idx_room_bans_room_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- room_enter_log.user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_enter_log'
          AND INDEX_NAME = 'user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_enter_log'
              AND INDEX_NAME = 'user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_enter_log'
              AND INDEX_NAME <> 'user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `room_enter_log` DROP INDEX `user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- room_user_wired_variables.idx_room_user_wired_variables_room_item (room_id,variable_item_id)
SET @polaris_drop_cols := 'room_id,variable_item_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_user_wired_variables'
          AND INDEX_NAME = 'idx_room_user_wired_variables_room_item'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_user_wired_variables'
              AND INDEX_NAME = 'idx_room_user_wired_variables_room_item')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_user_wired_variables'
              AND INDEX_NAME <> 'idx_room_user_wired_variables_room_item'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `room_user_wired_variables` DROP INDEX `idx_room_user_wired_variables_room_item`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- room_wired_array_values.idx_room_wired_array_definition (room_id,variable_item_id)
SET @polaris_drop_cols := 'room_id,variable_item_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_wired_array_values'
          AND INDEX_NAME = 'idx_room_wired_array_definition'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_wired_array_values'
              AND INDEX_NAME = 'idx_room_wired_array_definition')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_wired_array_values'
              AND INDEX_NAME <> 'idx_room_wired_array_definition'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `room_wired_array_values` DROP INDEX `idx_room_wired_array_definition`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- room_wired_variables.idx_room_wired_variables_room_item (room_id,variable_item_id)
SET @polaris_drop_cols := 'room_id,variable_item_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_wired_variables'
          AND INDEX_NAME = 'idx_room_wired_variables_room_item'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_wired_variables'
              AND INDEX_NAME = 'idx_room_wired_variables_room_item')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'room_wired_variables'
              AND INDEX_NAME <> 'idx_room_wired_variables_room_item'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `room_wired_variables` DROP INDEX `idx_room_wired_variables_room_item`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- support_tickets.id (id)
SET @polaris_drop_cols := 'id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'support_tickets'
          AND INDEX_NAME = 'id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'support_tickets'
              AND INDEX_NAME = 'id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'support_tickets'
              AND INDEX_NAME <> 'id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `support_tickets` DROP INDEX `id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- users_achievements.user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'users_achievements'
          AND INDEX_NAME = 'user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_achievements'
              AND INDEX_NAME = 'user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_achievements'
              AND INDEX_NAME <> 'user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `users_achievements` DROP INDEX `user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- users_achievements.idx_users_achievements_user_name (user_id,achievement_name)
SET @polaris_drop_cols := 'user_id,achievement_name';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'users_achievements'
          AND INDEX_NAME = 'idx_users_achievements_user_name'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_achievements'
              AND INDEX_NAME = 'idx_users_achievements_user_name')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_achievements'
              AND INDEX_NAME <> 'idx_users_achievements_user_name'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `users_achievements` DROP INDEX `idx_users_achievements_user_name`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- users_currency.userdata (user_id,type)
SET @polaris_drop_cols := 'user_id,type';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'users_currency'
          AND INDEX_NAME = 'userdata'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_currency'
              AND INDEX_NAME = 'userdata')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_currency'
              AND INDEX_NAME <> 'userdata'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND (x.cols = @polaris_drop_cols AND x.is_unique = 1)
    ),
    'ALTER TABLE `users_currency` DROP INDEX `userdata`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- users_earnings_claims.users_earnings_claims_user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'users_earnings_claims'
          AND INDEX_NAME = 'users_earnings_claims_user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_earnings_claims'
              AND INDEX_NAME = 'users_earnings_claims_user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'users_earnings_claims'
              AND INDEX_NAME <> 'users_earnings_claims_user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `users_earnings_claims` DROP INDEX `users_earnings_claims_user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- user_nick_icons.idx_user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'user_nick_icons'
          AND INDEX_NAME = 'idx_user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'user_nick_icons'
              AND INDEX_NAME = 'idx_user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'user_nick_icons'
              AND INDEX_NAME <> 'idx_user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `user_nick_icons` DROP INDEX `idx_user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;

-- user_prefixes.idx_user_id (user_id)
SET @polaris_drop_cols := 'user_id';
SET @polaris_drop_sql := IF(
    (
        SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',')
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'user_prefixes'
          AND INDEX_NAME = 'idx_user_id'
          AND SUB_PART IS NULL
        HAVING COUNT(*) = (
            SELECT COUNT(*)
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'user_prefixes'
              AND INDEX_NAME = 'idx_user_id')
    ) = @polaris_drop_cols
    AND EXISTS (
        SELECT 1
        FROM (
            SELECT
                GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') AS cols,
                MIN(NON_UNIQUE) = 0 AS is_unique,
                MAX(SUB_PART IS NOT NULL) AS partial
            FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'user_prefixes'
              AND INDEX_NAME <> 'idx_user_id'
            GROUP BY INDEX_NAME
        ) x
        WHERE x.partial = 0
          AND ((x.cols = @polaris_drop_cols AND x.is_unique = 1) OR LEFT(x.cols, CHAR_LENGTH(@polaris_drop_cols) + 1) = CONCAT(@polaris_drop_cols, ','))
    ),
    'ALTER TABLE `user_prefixes` DROP INDEX `idx_user_id`',
    'DO 0'
);
PREPARE polaris_drop_stmt FROM @polaris_drop_sql;
EXECUTE polaris_drop_stmt;
DEALLOCATE PREPARE polaris_drop_stmt;
