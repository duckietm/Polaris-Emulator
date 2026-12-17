-- Every table the emulator reads moves to utf8mb4, so names, mottos, bot chat lines, pet names, group
-- texts, poll questions and ban reasons can hold any character, emoji included, instead of turning them
-- into '?'. Tables still on latin1, utf8mb3 or another character set are converted with their data; a
-- table already fully on utf8mb4 is left alone, so a hotel that converted by hand keeps its collations.
-- Converted tables get utf8mb4_unicode_ci, a binary table utf8mb4_bin. A case-sensitive (_bin) column in
-- a table that is not binary, such as rooms.name, keeps a binary collation: its definition is read
-- before the table is converted and applied again afterwards. Tables the emulator does not know are not
-- touched.

SET SESSION group_concat_max_len = 1048576;

SET @polaris_utf8mb4_bin_achievement_resolutions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'achievement_resolutions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_achievement_resolutions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `achievement_resolutions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'achievement_resolutions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_achievement_resolutions := COALESCE(@polaris_utf8mb4_achievement_resolutions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_achievement_resolutions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_achievement_resolutions := IF(@polaris_utf8mb4_bin_achievement_resolutions IS NULL, 'DO 0', CONCAT('ALTER TABLE `achievement_resolutions` ', @polaris_utf8mb4_bin_achievement_resolutions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_achievement_resolutions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_achievements := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'achievements'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_achievements := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `achievements` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'achievements'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_achievements := COALESCE(@polaris_utf8mb4_achievements, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_achievements;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_achievements := IF(@polaris_utf8mb4_bin_achievements IS NULL, 'DO 0', CONCAT('ALTER TABLE `achievements` ', @polaris_utf8mb4_bin_achievements));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_achievements;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_achievements_talents := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'achievements_talents'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_achievements_talents := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `achievements_talents` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'achievements_talents'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_achievements_talents := COALESCE(@polaris_utf8mb4_achievements_talents, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_achievements_talents;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_achievements_talents := IF(@polaris_utf8mb4_bin_achievements_talents IS NULL, 'DO 0', CONCAT('ALTER TABLE `achievements_talents` ', @polaris_utf8mb4_bin_achievements_talents));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_achievements_talents;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_bans := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'bans'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_bans := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `bans` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'bans'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_bans := COALESCE(@polaris_utf8mb4_bans, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bans;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_bans := IF(@polaris_utf8mb4_bin_bans IS NULL, 'DO 0', CONCAT('ALTER TABLE `bans` ', @polaris_utf8mb4_bin_bans));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_bans;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_bot_chat_responses := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'bot_chat_responses'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_bot_chat_responses := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `bot_chat_responses` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'bot_chat_responses'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_bot_chat_responses := COALESCE(@polaris_utf8mb4_bot_chat_responses, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bot_chat_responses;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_bot_chat_responses := IF(@polaris_utf8mb4_bin_bot_chat_responses IS NULL, 'DO 0', CONCAT('ALTER TABLE `bot_chat_responses` ', @polaris_utf8mb4_bin_bot_chat_responses));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_bot_chat_responses;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_bot_serves := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'bot_serves'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_bot_serves := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `bot_serves` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'bot_serves'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_bot_serves := COALESCE(@polaris_utf8mb4_bot_serves, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bot_serves;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_bot_serves := IF(@polaris_utf8mb4_bin_bot_serves IS NULL, 'DO 0', CONCAT('ALTER TABLE `bot_serves` ', @polaris_utf8mb4_bin_bot_serves));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_bot_serves;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_bots := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'bots'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_bots := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `bots` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'bots'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_bots := COALESCE(@polaris_utf8mb4_bots, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bots;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_bots := IF(@polaris_utf8mb4_bin_bots IS NULL, 'DO 0', CONCAT('ALTER TABLE `bots` ', @polaris_utf8mb4_bin_bots));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_bots;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_builders_club_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'builders_club_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_builders_club_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `builders_club_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'builders_club_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_builders_club_items := COALESCE(@polaris_utf8mb4_builders_club_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_builders_club_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_builders_club_items := IF(@polaris_utf8mb4_bin_builders_club_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `builders_club_items` ', @polaris_utf8mb4_bin_builders_club_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_builders_club_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_calendar_campaigns := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'calendar_campaigns'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_calendar_campaigns := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `calendar_campaigns` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'calendar_campaigns'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_calendar_campaigns := COALESCE(@polaris_utf8mb4_calendar_campaigns, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_calendar_campaigns;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_calendar_campaigns := IF(@polaris_utf8mb4_bin_calendar_campaigns IS NULL, 'DO 0', CONCAT('ALTER TABLE `calendar_campaigns` ', @polaris_utf8mb4_bin_calendar_campaigns));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_calendar_campaigns;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_calendar_rewards := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'calendar_rewards'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_calendar_rewards := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `calendar_rewards` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'calendar_rewards'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_calendar_rewards := COALESCE(@polaris_utf8mb4_calendar_rewards, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_calendar_rewards;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_calendar_rewards := IF(@polaris_utf8mb4_bin_calendar_rewards IS NULL, 'DO 0', CONCAT('ALTER TABLE `calendar_rewards` ', @polaris_utf8mb4_bin_calendar_rewards));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_calendar_rewards;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_calendar_rewards_claimed := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'calendar_rewards_claimed'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_calendar_rewards_claimed := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `calendar_rewards_claimed` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'calendar_rewards_claimed'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_calendar_rewards_claimed := COALESCE(@polaris_utf8mb4_calendar_rewards_claimed, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_calendar_rewards_claimed;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_calendar_rewards_claimed := IF(@polaris_utf8mb4_bin_calendar_rewards_claimed IS NULL, 'DO 0', CONCAT('ALTER TABLE `calendar_rewards_claimed` ', @polaris_utf8mb4_bin_calendar_rewards_claimed));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_calendar_rewards_claimed;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_camera_competition_entries := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'camera_competition_entries'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_camera_competition_entries := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `camera_competition_entries` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'camera_competition_entries'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_camera_competition_entries := COALESCE(@polaris_utf8mb4_camera_competition_entries, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_camera_competition_entries;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_camera_competition_entries := IF(@polaris_utf8mb4_bin_camera_competition_entries IS NULL, 'DO 0', CONCAT('ALTER TABLE `camera_competition_entries` ', @polaris_utf8mb4_bin_camera_competition_entries));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_camera_competition_entries;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_camera_web := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'camera_web'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_camera_web := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `camera_web` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'camera_web'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_camera_web := COALESCE(@polaris_utf8mb4_camera_web, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_camera_web;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_camera_web := IF(@polaris_utf8mb4_bin_camera_web IS NULL, 'DO 0', CONCAT('ALTER TABLE `camera_web` ', @polaris_utf8mb4_bin_camera_web));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_camera_web;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_clothing := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_clothing'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_clothing := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_clothing` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_clothing'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_clothing := COALESCE(@polaris_utf8mb4_catalog_clothing, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_clothing;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_clothing := IF(@polaris_utf8mb4_bin_catalog_clothing IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_clothing` ', @polaris_utf8mb4_bin_catalog_clothing));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_clothing;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_club_offers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_club_offers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_club_offers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_club_offers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_club_offers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_club_offers := COALESCE(@polaris_utf8mb4_catalog_club_offers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_club_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_club_offers := IF(@polaris_utf8mb4_bin_catalog_club_offers IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_club_offers` ', @polaris_utf8mb4_bin_catalog_club_offers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_club_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_featured_pages := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_featured_pages'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_featured_pages := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_featured_pages` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_featured_pages'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_featured_pages := COALESCE(@polaris_utf8mb4_catalog_featured_pages, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_featured_pages;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_featured_pages := IF(@polaris_utf8mb4_bin_catalog_featured_pages IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_featured_pages` ', @polaris_utf8mb4_bin_catalog_featured_pages));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_featured_pages;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_id_sequences := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_id_sequences'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_id_sequences := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_id_sequences` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_id_sequences'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_id_sequences := COALESCE(@polaris_utf8mb4_catalog_id_sequences, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_id_sequences;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_id_sequences := IF(@polaris_utf8mb4_bin_catalog_id_sequences IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_id_sequences` ', @polaris_utf8mb4_bin_catalog_id_sequences));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_id_sequences;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_items := COALESCE(@polaris_utf8mb4_catalog_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_items := IF(@polaris_utf8mb4_bin_catalog_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_items` ', @polaris_utf8mb4_bin_catalog_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_items_bc := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_items_bc'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_items_bc := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_items_bc` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_items_bc'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_items_bc := COALESCE(@polaris_utf8mb4_catalog_items_bc, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_items_bc;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_items_bc := IF(@polaris_utf8mb4_bin_catalog_items_bc IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_items_bc` ', @polaris_utf8mb4_bin_catalog_items_bc));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_items_bc;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_items_limited := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_items_limited'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_items_limited := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_items_limited` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_items_limited'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_items_limited := COALESCE(@polaris_utf8mb4_catalog_items_limited, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_items_limited;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_items_limited := IF(@polaris_utf8mb4_bin_catalog_items_limited IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_items_limited` ', @polaris_utf8mb4_bin_catalog_items_limited));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_items_limited;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_manager_history := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_manager_history'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_manager_history := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_manager_history` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_manager_history'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_manager_history := COALESCE(@polaris_utf8mb4_catalog_manager_history, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_manager_history;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_manager_history := IF(@polaris_utf8mb4_bin_catalog_manager_history IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_manager_history` ', @polaris_utf8mb4_bin_catalog_manager_history));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_manager_history;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_manager_state := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_manager_state'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_manager_state := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_manager_state` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_manager_state'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_manager_state := COALESCE(@polaris_utf8mb4_catalog_manager_state, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_manager_state;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_manager_state := IF(@polaris_utf8mb4_bin_catalog_manager_state IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_manager_state` ', @polaris_utf8mb4_bin_catalog_manager_state));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_manager_state;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_pages := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_pages'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_pages := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_pages` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_pages'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_pages := COALESCE(@polaris_utf8mb4_catalog_pages, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_pages;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_pages := IF(@polaris_utf8mb4_bin_catalog_pages IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_pages` ', @polaris_utf8mb4_bin_catalog_pages));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_pages;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_pages_bc := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_pages_bc'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_pages_bc := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_pages_bc` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_pages_bc'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_pages_bc := COALESCE(@polaris_utf8mb4_catalog_pages_bc, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_pages_bc;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_pages_bc := IF(@polaris_utf8mb4_bin_catalog_pages_bc IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_pages_bc` ', @polaris_utf8mb4_bin_catalog_pages_bc));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_pages_bc;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_catalog_target_offers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'catalog_target_offers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_catalog_target_offers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `catalog_target_offers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'catalog_target_offers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_catalog_target_offers := COALESCE(@polaris_utf8mb4_catalog_target_offers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_catalog_target_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_catalog_target_offers := IF(@polaris_utf8mb4_bin_catalog_target_offers IS NULL, 'DO 0', CONCAT('ALTER TABLE `catalog_target_offers` ', @polaris_utf8mb4_bin_catalog_target_offers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_catalog_target_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_chat_bubbles := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'chat_bubbles'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_chat_bubbles := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `chat_bubbles` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'chat_bubbles'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_chat_bubbles := COALESCE(@polaris_utf8mb4_chat_bubbles, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_chat_bubbles;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_chat_bubbles := IF(@polaris_utf8mb4_bin_chat_bubbles IS NULL, 'DO 0', CONCAT('ALTER TABLE `chat_bubbles` ', @polaris_utf8mb4_bin_chat_bubbles));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_chat_bubbles;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_chatlogs_private := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'chatlogs_private'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_chatlogs_private := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `chatlogs_private` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'chatlogs_private'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_chatlogs_private := COALESCE(@polaris_utf8mb4_chatlogs_private, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_chatlogs_private;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_chatlogs_private := IF(@polaris_utf8mb4_bin_chatlogs_private IS NULL, 'DO 0', CONCAT('ALTER TABLE `chatlogs_private` ', @polaris_utf8mb4_bin_chatlogs_private));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_chatlogs_private;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_chatlogs_room := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'chatlogs_room'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_chatlogs_room := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `chatlogs_room` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'chatlogs_room'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_chatlogs_room := COALESCE(@polaris_utf8mb4_chatlogs_room, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_chatlogs_room;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_chatlogs_room := IF(@polaris_utf8mb4_bin_chatlogs_room IS NULL, 'DO 0', CONCAT('ALTER TABLE `chatlogs_room` ', @polaris_utf8mb4_bin_chatlogs_room));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_chatlogs_room;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_club_gift_claims := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'club_gift_claims'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_club_gift_claims := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `club_gift_claims` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'club_gift_claims'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_club_gift_claims := COALESCE(@polaris_utf8mb4_club_gift_claims, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_club_gift_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_club_gift_claims := IF(@polaris_utf8mb4_bin_club_gift_claims IS NULL, 'DO 0', CONCAT('ALTER TABLE `club_gift_claims` ', @polaris_utf8mb4_bin_club_gift_claims));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_club_gift_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_avatar_outfits := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_avatar_outfits'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_avatar_outfits := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_avatar_outfits` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_avatar_outfits'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_avatar_outfits := COALESCE(@polaris_utf8mb4_collectible_avatar_outfits, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_avatar_outfits;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_avatar_outfits := IF(@polaris_utf8mb4_bin_collectible_avatar_outfits IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_avatar_outfits` ', @polaris_utf8mb4_bin_collectible_avatar_outfits));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_avatar_outfits;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_claim_assets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_claim_assets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_claim_assets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_claim_assets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_claim_assets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_claim_assets := COALESCE(@polaris_utf8mb4_collectible_claim_assets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_claim_assets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_claim_assets := IF(@polaris_utf8mb4_bin_collectible_claim_assets IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_claim_assets` ', @polaris_utf8mb4_bin_collectible_claim_assets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_claim_assets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_collections := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_collections'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_collections := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_collections` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_collections'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_collections := COALESCE(@polaris_utf8mb4_collectible_collections, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_collections;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_collections := IF(@polaris_utf8mb4_bin_collectible_collections IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_collections` ', @polaris_utf8mb4_bin_collectible_collections));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_collections;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_level_rewards := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_level_rewards'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_level_rewards := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_level_rewards` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_level_rewards'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_level_rewards := COALESCE(@polaris_utf8mb4_collectible_level_rewards, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_level_rewards;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_level_rewards := IF(@polaris_utf8mb4_bin_collectible_level_rewards IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_level_rewards` ', @polaris_utf8mb4_bin_collectible_level_rewards));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_level_rewards;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_mint_token_offers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_mint_token_offers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_mint_token_offers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_mint_token_offers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_mint_token_offers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_mint_token_offers := COALESCE(@polaris_utf8mb4_collectible_mint_token_offers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_mint_token_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_mint_token_offers := IF(@polaris_utf8mb4_bin_collectible_mint_token_offers IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_mint_token_offers` ', @polaris_utf8mb4_bin_collectible_mint_token_offers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_mint_token_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_mintables := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_mintables'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_mintables := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_mintables` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_mintables'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_mintables := COALESCE(@polaris_utf8mb4_collectible_mintables, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_mintables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_mintables := IF(@polaris_utf8mb4_bin_collectible_mintables IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_mintables` ', @polaris_utf8mb4_bin_collectible_mintables));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_mintables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_products := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_products'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_products := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_products` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_products'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_products := COALESCE(@polaris_utf8mb4_collectible_products, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_products;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_products := IF(@polaris_utf8mb4_bin_collectible_products IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_products` ', @polaris_utf8mb4_bin_collectible_products));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_products;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_collectible_reward_boxes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'collectible_reward_boxes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_collectible_reward_boxes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `collectible_reward_boxes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'collectible_reward_boxes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_collectible_reward_boxes := COALESCE(@polaris_utf8mb4_collectible_reward_boxes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_collectible_reward_boxes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_collectible_reward_boxes := IF(@polaris_utf8mb4_bin_collectible_reward_boxes IS NULL, 'DO 0', CONCAT('ALTER TABLE `collectible_reward_boxes` ', @polaris_utf8mb4_bin_collectible_reward_boxes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_collectible_reward_boxes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_commandlogs := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'commandlogs'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_commandlogs := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `commandlogs` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'commandlogs'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_commandlogs := COALESCE(@polaris_utf8mb4_commandlogs, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_commandlogs;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_commandlogs := IF(@polaris_utf8mb4_bin_commandlogs IS NULL, 'DO 0', CONCAT('ALTER TABLE `commandlogs` ', @polaris_utf8mb4_bin_commandlogs));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_commandlogs;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_community_goal_contributions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'community_goal_contributions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_community_goal_contributions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `community_goal_contributions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'community_goal_contributions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_community_goal_contributions := COALESCE(@polaris_utf8mb4_community_goal_contributions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_community_goal_contributions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_community_goal_contributions := IF(@polaris_utf8mb4_bin_community_goal_contributions IS NULL, 'DO 0', CONCAT('ALTER TABLE `community_goal_contributions` ', @polaris_utf8mb4_bin_community_goal_contributions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_community_goal_contributions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_community_goal_prizes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'community_goal_prizes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_community_goal_prizes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `community_goal_prizes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'community_goal_prizes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_community_goal_prizes := COALESCE(@polaris_utf8mb4_community_goal_prizes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_community_goal_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_community_goal_prizes := IF(@polaris_utf8mb4_bin_community_goal_prizes IS NULL, 'DO 0', CONCAT('ALTER TABLE `community_goal_prizes` ', @polaris_utf8mb4_bin_community_goal_prizes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_community_goal_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_community_goal_rewards_claimed := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'community_goal_rewards_claimed'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_community_goal_rewards_claimed := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `community_goal_rewards_claimed` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'community_goal_rewards_claimed'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_community_goal_rewards_claimed := COALESCE(@polaris_utf8mb4_community_goal_rewards_claimed, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_community_goal_rewards_claimed;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_community_goal_rewards_claimed := IF(@polaris_utf8mb4_bin_community_goal_rewards_claimed IS NULL, 'DO 0', CONCAT('ALTER TABLE `community_goal_rewards_claimed` ', @polaris_utf8mb4_bin_community_goal_rewards_claimed));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_community_goal_rewards_claimed;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_community_goal_votes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'community_goal_votes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_community_goal_votes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `community_goal_votes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'community_goal_votes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_community_goal_votes := COALESCE(@polaris_utf8mb4_community_goal_votes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_community_goal_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_community_goal_votes := IF(@polaris_utf8mb4_bin_community_goal_votes IS NULL, 'DO 0', CONCAT('ALTER TABLE `community_goal_votes` ', @polaris_utf8mb4_bin_community_goal_votes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_community_goal_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_community_goals := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'community_goals'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_community_goals := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `community_goals` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'community_goals'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_community_goals := COALESCE(@polaris_utf8mb4_community_goals, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_community_goals;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_community_goals := IF(@polaris_utf8mb4_bin_community_goals IS NULL, 'DO 0', CONCAT('ALTER TABLE `community_goals` ', @polaris_utf8mb4_bin_community_goals));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_community_goals;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_crafting_altars_recipes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'crafting_altars_recipes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_crafting_altars_recipes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `crafting_altars_recipes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'crafting_altars_recipes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_crafting_altars_recipes := COALESCE(@polaris_utf8mb4_crafting_altars_recipes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_crafting_altars_recipes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_crafting_altars_recipes := IF(@polaris_utf8mb4_bin_crafting_altars_recipes IS NULL, 'DO 0', CONCAT('ALTER TABLE `crafting_altars_recipes` ', @polaris_utf8mb4_bin_crafting_altars_recipes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_crafting_altars_recipes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_crafting_recipes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'crafting_recipes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_crafting_recipes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `crafting_recipes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'crafting_recipes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_crafting_recipes := COALESCE(@polaris_utf8mb4_crafting_recipes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_crafting_recipes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_crafting_recipes := IF(@polaris_utf8mb4_bin_crafting_recipes IS NULL, 'DO 0', CONCAT('ALTER TABLE `crafting_recipes` ', @polaris_utf8mb4_bin_crafting_recipes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_crafting_recipes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_crafting_recipes_ingredients := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'crafting_recipes_ingredients'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_crafting_recipes_ingredients := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `crafting_recipes_ingredients` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'crafting_recipes_ingredients'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_crafting_recipes_ingredients := COALESCE(@polaris_utf8mb4_crafting_recipes_ingredients, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_crafting_recipes_ingredients;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_crafting_recipes_ingredients := IF(@polaris_utf8mb4_bin_crafting_recipes_ingredients IS NULL, 'DO 0', CONCAT('ALTER TABLE `crafting_recipes_ingredients` ', @polaris_utf8mb4_bin_crafting_recipes_ingredients));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_crafting_recipes_ingredients;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_custom_nick_icons_catalog := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'custom_nick_icons_catalog'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_custom_nick_icons_catalog := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `custom_nick_icons_catalog` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'custom_nick_icons_catalog'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_custom_nick_icons_catalog := COALESCE(@polaris_utf8mb4_custom_nick_icons_catalog, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_custom_nick_icons_catalog;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_custom_nick_icons_catalog := IF(@polaris_utf8mb4_bin_custom_nick_icons_catalog IS NULL, 'DO 0', CONCAT('ALTER TABLE `custom_nick_icons_catalog` ', @polaris_utf8mb4_bin_custom_nick_icons_catalog));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_custom_nick_icons_catalog;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_custom_prefix_blacklist := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'custom_prefix_blacklist'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_custom_prefix_blacklist := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `custom_prefix_blacklist` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'custom_prefix_blacklist'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_custom_prefix_blacklist := COALESCE(@polaris_utf8mb4_custom_prefix_blacklist, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_custom_prefix_blacklist;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_custom_prefix_blacklist := IF(@polaris_utf8mb4_bin_custom_prefix_blacklist IS NULL, 'DO 0', CONCAT('ALTER TABLE `custom_prefix_blacklist` ', @polaris_utf8mb4_bin_custom_prefix_blacklist));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_custom_prefix_blacklist;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_custom_prefix_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'custom_prefix_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_custom_prefix_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `custom_prefix_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'custom_prefix_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_custom_prefix_settings := COALESCE(@polaris_utf8mb4_custom_prefix_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_custom_prefix_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_custom_prefix_settings := IF(@polaris_utf8mb4_bin_custom_prefix_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `custom_prefix_settings` ', @polaris_utf8mb4_bin_custom_prefix_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_custom_prefix_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_custom_prefixes_catalog := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'custom_prefixes_catalog'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_custom_prefixes_catalog := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `custom_prefixes_catalog` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'custom_prefixes_catalog'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_custom_prefixes_catalog := COALESCE(@polaris_utf8mb4_custom_prefixes_catalog, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_custom_prefixes_catalog;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_custom_prefixes_catalog := IF(@polaris_utf8mb4_bin_custom_prefixes_catalog IS NULL, 'DO 0', CONCAT('ALTER TABLE `custom_prefixes_catalog` ', @polaris_utf8mb4_bin_custom_prefixes_catalog));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_custom_prefixes_catalog;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_daily_tasks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'daily_tasks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_daily_tasks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `daily_tasks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'daily_tasks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_daily_tasks := COALESCE(@polaris_utf8mb4_daily_tasks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_daily_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_daily_tasks := IF(@polaris_utf8mb4_bin_daily_tasks IS NULL, 'DO 0', CONCAT('ALTER TABLE `daily_tasks` ', @polaris_utf8mb4_bin_daily_tasks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_daily_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_emulator_api := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'emulator_api'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_emulator_api := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `emulator_api` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'emulator_api'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_emulator_api := COALESCE(@polaris_utf8mb4_emulator_api, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_emulator_api;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_emulator_api := IF(@polaris_utf8mb4_bin_emulator_api IS NULL, 'DO 0', CONCAT('ALTER TABLE `emulator_api` ', @polaris_utf8mb4_bin_emulator_api));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_emulator_api;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_emulator_errors := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'emulator_errors'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_emulator_errors := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `emulator_errors` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'emulator_errors'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_emulator_errors := COALESCE(@polaris_utf8mb4_emulator_errors, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_emulator_errors;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_emulator_errors := IF(@polaris_utf8mb4_bin_emulator_errors IS NULL, 'DO 0', CONCAT('ALTER TABLE `emulator_errors` ', @polaris_utf8mb4_bin_emulator_errors));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_emulator_errors;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_emulator_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'emulator_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_emulator_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `emulator_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'emulator_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_emulator_settings := COALESCE(@polaris_utf8mb4_emulator_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_emulator_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_emulator_settings := IF(@polaris_utf8mb4_bin_emulator_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `emulator_settings` ', @polaris_utf8mb4_bin_emulator_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_emulator_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_emulator_texts := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'emulator_texts'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_emulator_texts := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `emulator_texts` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'emulator_texts'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_emulator_texts := COALESCE(@polaris_utf8mb4_emulator_texts, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_emulator_texts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_emulator_texts := IF(@polaris_utf8mb4_bin_emulator_texts IS NULL, 'DO 0', CONCAT('ALTER TABLE `emulator_texts` ', @polaris_utf8mb4_bin_emulator_texts));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_emulator_texts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_furnidata_edit_log := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'furnidata_edit_log'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_furnidata_edit_log := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `furnidata_edit_log` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'furnidata_edit_log'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_furnidata_edit_log := COALESCE(@polaris_utf8mb4_furnidata_edit_log, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_furnidata_edit_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_furnidata_edit_log := IF(@polaris_utf8mb4_bin_furnidata_edit_log IS NULL, 'DO 0', CONCAT('ALTER TABLE `furnidata_edit_log` ', @polaris_utf8mb4_bin_furnidata_edit_log));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_furnidata_edit_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_gift_wrappers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'gift_wrappers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_gift_wrappers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `gift_wrappers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'gift_wrappers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_gift_wrappers := COALESCE(@polaris_utf8mb4_gift_wrappers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_gift_wrappers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_gift_wrappers := IF(@polaris_utf8mb4_bin_gift_wrappers IS NULL, 'DO 0', CONCAT('ALTER TABLE `gift_wrappers` ', @polaris_utf8mb4_bin_gift_wrappers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_gift_wrappers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_groups_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'groups_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_groups_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `groups_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'groups_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_groups_items := COALESCE(@polaris_utf8mb4_groups_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_groups_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_groups_items := IF(@polaris_utf8mb4_bin_groups_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `groups_items` ', @polaris_utf8mb4_bin_groups_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_groups_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guide_tours := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guide_tours'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guide_tours := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guide_tours` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guide_tours'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guide_tours := COALESCE(@polaris_utf8mb4_guide_tours, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guide_tours;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guide_tours := IF(@polaris_utf8mb4_bin_guide_tours IS NULL, 'DO 0', CONCAT('ALTER TABLE `guide_tours` ', @polaris_utf8mb4_bin_guide_tours));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guide_tours;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guild_forum_views := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guild_forum_views'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guild_forum_views := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guild_forum_views` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guild_forum_views'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guild_forum_views := COALESCE(@polaris_utf8mb4_guild_forum_views, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guild_forum_views;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guild_forum_views := IF(@polaris_utf8mb4_bin_guild_forum_views IS NULL, 'DO 0', CONCAT('ALTER TABLE `guild_forum_views` ', @polaris_utf8mb4_bin_guild_forum_views));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guild_forum_views;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guilds := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guilds'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guilds := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guilds` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guilds'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guilds := COALESCE(@polaris_utf8mb4_guilds, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guilds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guilds := IF(@polaris_utf8mb4_bin_guilds IS NULL, 'DO 0', CONCAT('ALTER TABLE `guilds` ', @polaris_utf8mb4_bin_guilds));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guilds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guilds_elements := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guilds_elements'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guilds_elements := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guilds_elements` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guilds_elements'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guilds_elements := COALESCE(@polaris_utf8mb4_guilds_elements, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guilds_elements;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guilds_elements := IF(@polaris_utf8mb4_bin_guilds_elements IS NULL, 'DO 0', CONCAT('ALTER TABLE `guilds_elements` ', @polaris_utf8mb4_bin_guilds_elements));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guilds_elements;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guilds_forums_comments := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guilds_forums_comments'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guilds_forums_comments := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guilds_forums_comments` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guilds_forums_comments'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guilds_forums_comments := COALESCE(@polaris_utf8mb4_guilds_forums_comments, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guilds_forums_comments;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guilds_forums_comments := IF(@polaris_utf8mb4_bin_guilds_forums_comments IS NULL, 'DO 0', CONCAT('ALTER TABLE `guilds_forums_comments` ', @polaris_utf8mb4_bin_guilds_forums_comments));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guilds_forums_comments;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guilds_forums_threads := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guilds_forums_threads'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guilds_forums_threads := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guilds_forums_threads` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guilds_forums_threads'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guilds_forums_threads := COALESCE(@polaris_utf8mb4_guilds_forums_threads, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guilds_forums_threads;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guilds_forums_threads := IF(@polaris_utf8mb4_bin_guilds_forums_threads IS NULL, 'DO 0', CONCAT('ALTER TABLE `guilds_forums_threads` ', @polaris_utf8mb4_bin_guilds_forums_threads));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guilds_forums_threads;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_guilds_members := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'guilds_members'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_guilds_members := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `guilds_members` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'guilds_members'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_guilds_members := COALESCE(@polaris_utf8mb4_guilds_members, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_guilds_members;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_guilds_members := IF(@polaris_utf8mb4_bin_guilds_members IS NULL, 'DO 0', CONCAT('ALTER TABLE `guilds_members` ', @polaris_utf8mb4_bin_guilds_members));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_guilds_members;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_habbicon_collections := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'habbicon_collections'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_habbicon_collections := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `habbicon_collections` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'habbicon_collections'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_habbicon_collections := COALESCE(@polaris_utf8mb4_habbicon_collections, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_habbicon_collections;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_habbicon_collections := IF(@polaris_utf8mb4_bin_habbicon_collections IS NULL, 'DO 0', CONCAT('ALTER TABLE `habbicon_collections` ', @polaris_utf8mb4_bin_habbicon_collections));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_habbicon_collections;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_habbicons := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'habbicons'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_habbicons := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `habbicons` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'habbicons'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_habbicons := COALESCE(@polaris_utf8mb4_habbicons, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_habbicons;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_habbicons := IF(@polaris_utf8mb4_bin_habbicons IS NULL, 'DO 0', CONCAT('ALTER TABLE `habbicons` ', @polaris_utf8mb4_bin_habbicons));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_habbicons;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_habbo_mentions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'habbo_mentions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_habbo_mentions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `habbo_mentions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'habbo_mentions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_habbo_mentions := COALESCE(@polaris_utf8mb4_habbo_mentions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_habbo_mentions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_habbo_mentions := IF(@polaris_utf8mb4_bin_habbo_mentions IS NULL, 'DO 0', CONCAT('ALTER TABLE `habbo_mentions` ', @polaris_utf8mb4_bin_habbo_mentions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_habbo_mentions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_hot_looks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'hot_looks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_hot_looks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `hot_looks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'hot_looks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_hot_looks := COALESCE(@polaris_utf8mb4_hot_looks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_hot_looks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_hot_looks := IF(@polaris_utf8mb4_bin_hot_looks IS NULL, 'DO 0', CONCAT('ALTER TABLE `hot_looks` ', @polaris_utf8mb4_bin_hot_looks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_hot_looks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_hotelview_landing_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'hotelview_landing_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_hotelview_landing_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `hotelview_landing_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'hotelview_landing_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_hotelview_landing_settings := COALESCE(@polaris_utf8mb4_hotelview_landing_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_hotelview_landing_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_hotelview_landing_settings := IF(@polaris_utf8mb4_bin_hotelview_landing_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `hotelview_landing_settings` ', @polaris_utf8mb4_bin_hotelview_landing_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_hotelview_landing_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_hotelview_landing_slots := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'hotelview_landing_slots'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_hotelview_landing_slots := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `hotelview_landing_slots` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'hotelview_landing_slots'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_hotelview_landing_slots := COALESCE(@polaris_utf8mb4_hotelview_landing_slots, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_hotelview_landing_slots;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_hotelview_landing_slots := IF(@polaris_utf8mb4_bin_hotelview_landing_slots IS NULL, 'DO 0', CONCAT('ALTER TABLE `hotelview_landing_slots` ', @polaris_utf8mb4_bin_hotelview_landing_slots));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_hotelview_landing_slots;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_hotelview_landing_votes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'hotelview_landing_votes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_hotelview_landing_votes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `hotelview_landing_votes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'hotelview_landing_votes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_hotelview_landing_votes := COALESCE(@polaris_utf8mb4_hotelview_landing_votes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_hotelview_landing_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_hotelview_landing_votes := IF(@polaris_utf8mb4_bin_hotelview_landing_votes IS NULL, 'DO 0', CONCAT('ALTER TABLE `hotelview_landing_votes` ', @polaris_utf8mb4_bin_hotelview_landing_votes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_hotelview_landing_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_hotelview_news := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'hotelview_news'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_hotelview_news := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `hotelview_news` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'hotelview_news'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_hotelview_news := COALESCE(@polaris_utf8mb4_hotelview_news, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_hotelview_news;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_hotelview_news := IF(@polaris_utf8mb4_bin_hotelview_news IS NULL, 'DO 0', CONCAT('ALTER TABLE `hotelview_news` ', @polaris_utf8mb4_bin_hotelview_news));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_hotelview_news;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_housekeeping_log := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'housekeeping_log'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_housekeeping_log := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `housekeeping_log` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'housekeeping_log'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_housekeeping_log := COALESCE(@polaris_utf8mb4_housekeeping_log, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_housekeeping_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_housekeeping_log := IF(@polaris_utf8mb4_bin_housekeeping_log IS NULL, 'DO 0', CONCAT('ALTER TABLE `housekeeping_log` ', @polaris_utf8mb4_bin_housekeeping_log));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_housekeeping_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_housekeeping_user_notes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'housekeeping_user_notes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_housekeeping_user_notes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `housekeeping_user_notes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'housekeeping_user_notes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_housekeeping_user_notes := COALESCE(@polaris_utf8mb4_housekeeping_user_notes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_housekeeping_user_notes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_housekeeping_user_notes := IF(@polaris_utf8mb4_bin_housekeeping_user_notes IS NULL, 'DO 0', CONCAT('ALTER TABLE `housekeeping_user_notes` ', @polaris_utf8mb4_bin_housekeeping_user_notes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_housekeeping_user_notes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_infostand_backgrounds := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'infostand_backgrounds'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_infostand_backgrounds := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `infostand_backgrounds` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'infostand_backgrounds'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_infostand_backgrounds := COALESCE(@polaris_utf8mb4_infostand_backgrounds, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_infostand_backgrounds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_infostand_backgrounds := IF(@polaris_utf8mb4_bin_infostand_backgrounds IS NULL, 'DO 0', CONCAT('ALTER TABLE `infostand_backgrounds` ', @polaris_utf8mb4_bin_infostand_backgrounds));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_infostand_backgrounds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_item_plants := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'item_plants'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_item_plants := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `item_plants` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'item_plants'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_item_plants := COALESCE(@polaris_utf8mb4_item_plants, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_item_plants;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_item_plants := IF(@polaris_utf8mb4_bin_item_plants IS NULL, 'DO 0', CONCAT('ALTER TABLE `item_plants` ', @polaris_utf8mb4_bin_item_plants));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_item_plants;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_item_plants_data := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'item_plants_data'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_item_plants_data := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `item_plants_data` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'item_plants_data'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_item_plants_data := COALESCE(@polaris_utf8mb4_item_plants_data, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_item_plants_data;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_item_plants_data := IF(@polaris_utf8mb4_bin_item_plants_data IS NULL, 'DO 0', CONCAT('ALTER TABLE `item_plants_data` ', @polaris_utf8mb4_bin_item_plants_data));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_item_plants_data;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items := COALESCE(@polaris_utf8mb4_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items := IF(@polaris_utf8mb4_bin_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `items` ', @polaris_utf8mb4_bin_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items_base := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items_base'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items_base := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items_base` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items_base'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items_base := COALESCE(@polaris_utf8mb4_items_base, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items_base;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items_base := IF(@polaris_utf8mb4_bin_items_base IS NULL, 'DO 0', CONCAT('ALTER TABLE `items_base` ', @polaris_utf8mb4_bin_items_base));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items_base;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items_crackable := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items_crackable'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items_crackable := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items_crackable` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items_crackable'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items_crackable := COALESCE(@polaris_utf8mb4_items_crackable, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items_crackable;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items_crackable := IF(@polaris_utf8mb4_bin_items_crackable IS NULL, 'DO 0', CONCAT('ALTER TABLE `items_crackable` ', @polaris_utf8mb4_bin_items_crackable));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items_crackable;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items_highscore_data := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items_highscore_data'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items_highscore_data := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items_highscore_data` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items_highscore_data'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items_highscore_data := COALESCE(@polaris_utf8mb4_items_highscore_data, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items_highscore_data;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items_highscore_data := IF(@polaris_utf8mb4_bin_items_highscore_data IS NULL, 'DO 0', CONCAT('ALTER TABLE `items_highscore_data` ', @polaris_utf8mb4_bin_items_highscore_data));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items_highscore_data;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items_hoppers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items_hoppers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items_hoppers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items_hoppers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items_hoppers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items_hoppers := COALESCE(@polaris_utf8mb4_items_hoppers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items_hoppers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items_hoppers := IF(@polaris_utf8mb4_bin_items_hoppers IS NULL, 'DO 0', CONCAT('ALTER TABLE `items_hoppers` ', @polaris_utf8mb4_bin_items_hoppers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items_hoppers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items_presents := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items_presents'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items_presents := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items_presents` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items_presents'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items_presents := COALESCE(@polaris_utf8mb4_items_presents, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items_presents;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items_presents := IF(@polaris_utf8mb4_bin_items_presents IS NULL, 'DO 0', CONCAT('ALTER TABLE `items_presents` ', @polaris_utf8mb4_bin_items_presents));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items_presents;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_items_teleports := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'items_teleports'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_items_teleports := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `items_teleports` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'items_teleports'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_items_teleports := COALESCE(@polaris_utf8mb4_items_teleports, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_items_teleports;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_items_teleports := IF(@polaris_utf8mb4_bin_items_teleports IS NULL, 'DO 0', CONCAT('ALTER TABLE `items_teleports` ', @polaris_utf8mb4_bin_items_teleports));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_items_teleports;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_logs_economy := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'logs_economy'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_logs_economy := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `logs_economy` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'logs_economy'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_logs_economy := COALESCE(@polaris_utf8mb4_logs_economy, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_logs_economy;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_logs_economy := IF(@polaris_utf8mb4_bin_logs_economy IS NULL, 'DO 0', CONCAT('ALTER TABLE `logs_economy` ', @polaris_utf8mb4_bin_logs_economy));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_logs_economy;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_logs_hc_payday := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'logs_hc_payday'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_logs_hc_payday := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `logs_hc_payday` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'logs_hc_payday'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_logs_hc_payday := COALESCE(@polaris_utf8mb4_logs_hc_payday, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_logs_hc_payday;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_logs_hc_payday := IF(@polaris_utf8mb4_bin_logs_hc_payday IS NULL, 'DO 0', CONCAT('ALTER TABLE `logs_hc_payday` ', @polaris_utf8mb4_bin_logs_hc_payday));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_logs_hc_payday;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_logs_shop_purchases := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'logs_shop_purchases'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_logs_shop_purchases := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `logs_shop_purchases` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'logs_shop_purchases'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_logs_shop_purchases := COALESCE(@polaris_utf8mb4_logs_shop_purchases, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_logs_shop_purchases;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_logs_shop_purchases := IF(@polaris_utf8mb4_bin_logs_shop_purchases IS NULL, 'DO 0', CONCAT('ALTER TABLE `logs_shop_purchases` ', @polaris_utf8mb4_bin_logs_shop_purchases));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_logs_shop_purchases;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_logs_soundboard := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'logs_soundboard'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_logs_soundboard := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `logs_soundboard` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'logs_soundboard'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_logs_soundboard := COALESCE(@polaris_utf8mb4_logs_soundboard, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_logs_soundboard;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_logs_soundboard := IF(@polaris_utf8mb4_bin_logs_soundboard IS NULL, 'DO 0', CONCAT('ALTER TABLE `logs_soundboard` ', @polaris_utf8mb4_bin_logs_soundboard));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_logs_soundboard;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_marketplace_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'marketplace_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_marketplace_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `marketplace_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'marketplace_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_marketplace_items := COALESCE(@polaris_utf8mb4_marketplace_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_marketplace_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_marketplace_items := IF(@polaris_utf8mb4_bin_marketplace_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `marketplace_items` ', @polaris_utf8mb4_bin_marketplace_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_marketplace_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_categories := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_categories'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_categories := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_categories` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_categories'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_categories := COALESCE(@polaris_utf8mb4_messenger_categories, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_categories;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_categories := IF(@polaris_utf8mb4_bin_messenger_categories IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_categories` ', @polaris_utf8mb4_bin_messenger_categories));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_categories;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_conversations := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_conversations'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_conversations := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_conversations` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_conversations'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_conversations := COALESCE(@polaris_utf8mb4_messenger_conversations, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_conversations;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_conversations := IF(@polaris_utf8mb4_bin_messenger_conversations IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_conversations` ', @polaris_utf8mb4_bin_messenger_conversations));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_conversations;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_friendrequests := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_friendrequests'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_friendrequests := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_friendrequests` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_friendrequests'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_friendrequests := COALESCE(@polaris_utf8mb4_messenger_friendrequests, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_friendrequests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_friendrequests := IF(@polaris_utf8mb4_bin_messenger_friendrequests IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_friendrequests` ', @polaris_utf8mb4_bin_messenger_friendrequests));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_friendrequests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_friendships := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_friendships'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_friendships := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_friendships` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_friendships'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_friendships := COALESCE(@polaris_utf8mb4_messenger_friendships, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_friendships;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_friendships := IF(@polaris_utf8mb4_bin_messenger_friendships IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_friendships` ', @polaris_utf8mb4_bin_messenger_friendships));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_friendships;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_members := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_members'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_members := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_members` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_members'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_members := COALESCE(@polaris_utf8mb4_messenger_members, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_members;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_members := IF(@polaris_utf8mb4_bin_messenger_members IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_members` ', @polaris_utf8mb4_bin_messenger_members));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_members;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_messages := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_messages'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_messages := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_messages` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_messages'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_messages := COALESCE(@polaris_utf8mb4_messenger_messages, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_messages;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_messages := IF(@polaris_utf8mb4_bin_messenger_messages IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_messages` ', @polaris_utf8mb4_bin_messenger_messages));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_messages;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_messenger_offline := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'messenger_offline'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_messenger_offline := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `messenger_offline` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'messenger_offline'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_messenger_offline := COALESCE(@polaris_utf8mb4_messenger_offline, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_messenger_offline;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_messenger_offline := IF(@polaris_utf8mb4_bin_messenger_offline IS NULL, 'DO 0', CONCAT('ALTER TABLE `messenger_offline` ', @polaris_utf8mb4_bin_messenger_offline));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_messenger_offline;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_mystery_box_prizes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'mystery_box_prizes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_mystery_box_prizes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `mystery_box_prizes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'mystery_box_prizes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_mystery_box_prizes := COALESCE(@polaris_utf8mb4_mystery_box_prizes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_mystery_box_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_mystery_box_prizes := IF(@polaris_utf8mb4_bin_mystery_box_prizes IS NULL, 'DO 0', CONCAT('ALTER TABLE `mystery_box_prizes` ', @polaris_utf8mb4_bin_mystery_box_prizes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_mystery_box_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_namechange_log := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'namechange_log'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_namechange_log := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `namechange_log` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'namechange_log'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_namechange_log := COALESCE(@polaris_utf8mb4_namechange_log, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_namechange_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_namechange_log := IF(@polaris_utf8mb4_bin_namechange_log IS NULL, 'DO 0', CONCAT('ALTER TABLE `namechange_log` ', @polaris_utf8mb4_bin_namechange_log));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_namechange_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_navigator_filter := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'navigator_filter'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_navigator_filter := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `navigator_filter` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'navigator_filter'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_navigator_filter := COALESCE(@polaris_utf8mb4_navigator_filter, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_navigator_filter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_navigator_filter := IF(@polaris_utf8mb4_bin_navigator_filter IS NULL, 'DO 0', CONCAT('ALTER TABLE `navigator_filter` ', @polaris_utf8mb4_bin_navigator_filter));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_navigator_filter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_navigator_flatcats := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'navigator_flatcats'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_navigator_flatcats := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `navigator_flatcats` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'navigator_flatcats'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_navigator_flatcats := COALESCE(@polaris_utf8mb4_navigator_flatcats, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_navigator_flatcats;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_navigator_flatcats := IF(@polaris_utf8mb4_bin_navigator_flatcats IS NULL, 'DO 0', CONCAT('ALTER TABLE `navigator_flatcats` ', @polaris_utf8mb4_bin_navigator_flatcats));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_navigator_flatcats;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_navigator_lifted_rooms := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'navigator_lifted_rooms'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_navigator_lifted_rooms := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `navigator_lifted_rooms` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'navigator_lifted_rooms'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_navigator_lifted_rooms := COALESCE(@polaris_utf8mb4_navigator_lifted_rooms, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_navigator_lifted_rooms;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_navigator_lifted_rooms := IF(@polaris_utf8mb4_bin_navigator_lifted_rooms IS NULL, 'DO 0', CONCAT('ALTER TABLE `navigator_lifted_rooms` ', @polaris_utf8mb4_bin_navigator_lifted_rooms));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_navigator_lifted_rooms;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_navigator_publiccats := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'navigator_publiccats'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_navigator_publiccats := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `navigator_publiccats` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'navigator_publiccats'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_navigator_publiccats := COALESCE(@polaris_utf8mb4_navigator_publiccats, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_navigator_publiccats;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_navigator_publiccats := IF(@polaris_utf8mb4_bin_navigator_publiccats IS NULL, 'DO 0', CONCAT('ALTER TABLE `navigator_publiccats` ', @polaris_utf8mb4_bin_navigator_publiccats));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_navigator_publiccats;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_navigator_publics := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'navigator_publics'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_navigator_publics := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `navigator_publics` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'navigator_publics'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_navigator_publics := COALESCE(@polaris_utf8mb4_navigator_publics, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_navigator_publics;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_navigator_publics := IF(@polaris_utf8mb4_bin_navigator_publics IS NULL, 'DO 0', CONCAT('ALTER TABLE `navigator_publics` ', @polaris_utf8mb4_bin_navigator_publics));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_navigator_publics;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_nux_gifts := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'nux_gifts'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_nux_gifts := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `nux_gifts` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'nux_gifts'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_nux_gifts := COALESCE(@polaris_utf8mb4_nux_gifts, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_nux_gifts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_nux_gifts := IF(@polaris_utf8mb4_bin_nux_gifts IS NULL, 'DO 0', CONCAT('ALTER TABLE `nux_gifts` ', @polaris_utf8mb4_bin_nux_gifts));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_nux_gifts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_password_resets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'password_resets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_password_resets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `password_resets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'password_resets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_password_resets := COALESCE(@polaris_utf8mb4_password_resets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_password_resets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_password_resets := IF(@polaris_utf8mb4_bin_password_resets IS NULL, 'DO 0', CONCAT('ALTER TABLE `password_resets` ', @polaris_utf8mb4_bin_password_resets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_password_resets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_permission_audit := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'permission_audit'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_permission_audit := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `permission_audit` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'permission_audit'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_permission_audit := COALESCE(@polaris_utf8mb4_permission_audit, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_permission_audit;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_permission_audit := IF(@polaris_utf8mb4_bin_permission_audit IS NULL, 'DO 0', CONCAT('ALTER TABLE `permission_audit` ', @polaris_utf8mb4_bin_permission_audit));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_permission_audit;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_permission_definitions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'permission_definitions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_permission_definitions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `permission_definitions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'permission_definitions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_permission_definitions := COALESCE(@polaris_utf8mb4_permission_definitions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_permission_definitions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_permission_definitions := IF(@polaris_utf8mb4_bin_permission_definitions IS NULL, 'DO 0', CONCAT('ALTER TABLE `permission_definitions` ', @polaris_utf8mb4_bin_permission_definitions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_permission_definitions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_permission_ranks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'permission_ranks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_permission_ranks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `permission_ranks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'permission_ranks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_permission_ranks := COALESCE(@polaris_utf8mb4_permission_ranks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_permission_ranks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_permission_ranks := IF(@polaris_utf8mb4_bin_permission_ranks IS NULL, 'DO 0', CONCAT('ALTER TABLE `permission_ranks` ', @polaris_utf8mb4_bin_permission_ranks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_permission_ranks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_permissions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'permissions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_permissions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `permissions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'permissions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_permissions := COALESCE(@polaris_utf8mb4_permissions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_permissions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_permissions := IF(@polaris_utf8mb4_bin_permissions IS NULL, 'DO 0', CONCAT('ALTER TABLE `permissions` ', @polaris_utf8mb4_bin_permissions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_permissions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_actions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_actions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_actions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_actions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_actions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_actions := COALESCE(@polaris_utf8mb4_pet_actions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_actions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_actions := IF(@polaris_utf8mb4_bin_pet_actions IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_actions` ', @polaris_utf8mb4_bin_pet_actions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_actions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_breeding := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_breeding'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_breeding := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_breeding` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_breeding'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_breeding := COALESCE(@polaris_utf8mb4_pet_breeding, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_breeding;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_breeding := IF(@polaris_utf8mb4_bin_pet_breeding IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_breeding` ', @polaris_utf8mb4_bin_pet_breeding));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_breeding;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_breeding_races := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_breeding_races'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_breeding_races := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_breeding_races` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_breeding_races'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_breeding_races := COALESCE(@polaris_utf8mb4_pet_breeding_races, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_breeding_races;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_breeding_races := IF(@polaris_utf8mb4_bin_pet_breeding_races IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_breeding_races` ', @polaris_utf8mb4_bin_pet_breeding_races));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_breeding_races;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_breeds := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_breeds'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_breeds := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_breeds` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_breeds'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_breeds := COALESCE(@polaris_utf8mb4_pet_breeds, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_breeds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_breeds := IF(@polaris_utf8mb4_bin_pet_breeds IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_breeds` ', @polaris_utf8mb4_bin_pet_breeds));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_breeds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_commands := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_commands'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_commands := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_commands` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_commands'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_commands := COALESCE(@polaris_utf8mb4_pet_commands, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_commands;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_commands := IF(@polaris_utf8mb4_bin_pet_commands IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_commands` ', @polaris_utf8mb4_bin_pet_commands));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_commands;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_commands_data := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_commands_data'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_commands_data := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_commands_data` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_commands_data'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_commands_data := COALESCE(@polaris_utf8mb4_pet_commands_data, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_commands_data;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_commands_data := IF(@polaris_utf8mb4_bin_pet_commands_data IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_commands_data` ', @polaris_utf8mb4_bin_pet_commands_data));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_commands_data;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_drinks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_drinks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_drinks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_drinks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_drinks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_drinks := COALESCE(@polaris_utf8mb4_pet_drinks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_drinks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_drinks := IF(@polaris_utf8mb4_bin_pet_drinks IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_drinks` ', @polaris_utf8mb4_bin_pet_drinks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_drinks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_foods := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_foods'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_foods := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_foods` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_foods'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_foods := COALESCE(@polaris_utf8mb4_pet_foods, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_foods;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_foods := IF(@polaris_utf8mb4_bin_pet_foods IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_foods` ', @polaris_utf8mb4_bin_pet_foods));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_foods;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_items := COALESCE(@polaris_utf8mb4_pet_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_items := IF(@polaris_utf8mb4_bin_pet_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_items` ', @polaris_utf8mb4_bin_pet_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_pet_vocals := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'pet_vocals'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_pet_vocals := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `pet_vocals` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'pet_vocals'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_pet_vocals := COALESCE(@polaris_utf8mb4_pet_vocals, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_pet_vocals;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_pet_vocals := IF(@polaris_utf8mb4_bin_pet_vocals IS NULL, 'DO 0', CONCAT('ALTER TABLE `pet_vocals` ', @polaris_utf8mb4_bin_pet_vocals));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_pet_vocals;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_polls := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'polls'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_polls := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `polls` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'polls'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_polls := COALESCE(@polaris_utf8mb4_polls, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_polls;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_polls := IF(@polaris_utf8mb4_bin_polls IS NULL, 'DO 0', CONCAT('ALTER TABLE `polls` ', @polaris_utf8mb4_bin_polls));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_polls;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_polls_answers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'polls_answers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_polls_answers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `polls_answers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'polls_answers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_polls_answers := COALESCE(@polaris_utf8mb4_polls_answers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_polls_answers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_polls_answers := IF(@polaris_utf8mb4_bin_polls_answers IS NULL, 'DO 0', CONCAT('ALTER TABLE `polls_answers` ', @polaris_utf8mb4_bin_polls_answers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_polls_answers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_polls_questions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'polls_questions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_polls_questions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `polls_questions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'polls_questions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_polls_questions := COALESCE(@polaris_utf8mb4_polls_questions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_polls_questions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_polls_questions := IF(@polaris_utf8mb4_bin_polls_questions IS NULL, 'DO 0', CONCAT('ALTER TABLE `polls_questions` ', @polaris_utf8mb4_bin_polls_questions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_polls_questions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_quests := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'quests'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_quests := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `quests` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'quests'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_quests := COALESCE(@polaris_utf8mb4_quests, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_quests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_quests := IF(@polaris_utf8mb4_bin_quests IS NULL, 'DO 0', CONCAT('ALTER TABLE `quests` ', @polaris_utf8mb4_bin_quests));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_quests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_random_words := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'random_words'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_random_words := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `random_words` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'random_words'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_random_words := COALESCE(@polaris_utf8mb4_random_words, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_random_words;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_random_words := IF(@polaris_utf8mb4_bin_random_words IS NULL, 'DO 0', CONCAT('ALTER TABLE `random_words` ', @polaris_utf8mb4_bin_random_words));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_random_words;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_recycler_prizes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'recycler_prizes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_recycler_prizes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `recycler_prizes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'recycler_prizes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_recycler_prizes := COALESCE(@polaris_utf8mb4_recycler_prizes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_recycler_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_recycler_prizes := IF(@polaris_utf8mb4_bin_recycler_prizes IS NULL, 'DO 0', CONCAT('ALTER TABLE `recycler_prizes` ', @polaris_utf8mb4_bin_recycler_prizes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_recycler_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_reward_track_prizes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'reward_track_prizes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_reward_track_prizes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `reward_track_prizes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'reward_track_prizes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_reward_track_prizes := COALESCE(@polaris_utf8mb4_reward_track_prizes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_reward_track_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_reward_track_prizes := IF(@polaris_utf8mb4_bin_reward_track_prizes IS NULL, 'DO 0', CONCAT('ALTER TABLE `reward_track_prizes` ', @polaris_utf8mb4_bin_reward_track_prizes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_reward_track_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_reward_track_task_levels := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'reward_track_task_levels'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_reward_track_task_levels := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `reward_track_task_levels` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'reward_track_task_levels'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_reward_track_task_levels := COALESCE(@polaris_utf8mb4_reward_track_task_levels, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_reward_track_task_levels;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_reward_track_task_levels := IF(@polaris_utf8mb4_bin_reward_track_task_levels IS NULL, 'DO 0', CONCAT('ALTER TABLE `reward_track_task_levels` ', @polaris_utf8mb4_bin_reward_track_task_levels));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_reward_track_task_levels;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_reward_track_tasks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'reward_track_tasks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_reward_track_tasks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `reward_track_tasks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'reward_track_tasks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_reward_track_tasks := COALESCE(@polaris_utf8mb4_reward_track_tasks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_reward_track_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_reward_track_tasks := IF(@polaris_utf8mb4_bin_reward_track_tasks IS NULL, 'DO 0', CONCAT('ALTER TABLE `reward_track_tasks` ', @polaris_utf8mb4_bin_reward_track_tasks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_reward_track_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_reward_track_texts := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'reward_track_texts'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_reward_track_texts := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `reward_track_texts` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'reward_track_texts'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_reward_track_texts := COALESCE(@polaris_utf8mb4_reward_track_texts, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_reward_track_texts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_reward_track_texts := IF(@polaris_utf8mb4_bin_reward_track_texts IS NULL, 'DO 0', CONCAT('ALTER TABLE `reward_track_texts` ', @polaris_utf8mb4_bin_reward_track_texts));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_reward_track_texts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_reward_tracks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'reward_tracks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_reward_tracks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `reward_tracks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'reward_tracks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_reward_tracks := COALESCE(@polaris_utf8mb4_reward_tracks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_reward_tracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_reward_tracks := IF(@polaris_utf8mb4_bin_reward_tracks IS NULL, 'DO 0', CONCAT('ALTER TABLE `reward_tracks` ', @polaris_utf8mb4_bin_reward_tracks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_reward_tracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_bans := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_bans'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_bans := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_bans` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_bans'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_bans := COALESCE(@polaris_utf8mb4_room_bans, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_bans;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_bans := IF(@polaris_utf8mb4_bin_room_bans IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_bans` ', @polaris_utf8mb4_bin_room_bans));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_bans;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_competition_entries := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_competition_entries'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_competition_entries := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_competition_entries` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_competition_entries'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_competition_entries := COALESCE(@polaris_utf8mb4_room_competition_entries, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_competition_entries;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_competition_entries := IF(@polaris_utf8mb4_bin_room_competition_entries IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_competition_entries` ', @polaris_utf8mb4_bin_room_competition_entries));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_competition_entries;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_competition_votes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_competition_votes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_competition_votes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_competition_votes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_competition_votes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_competition_votes := COALESCE(@polaris_utf8mb4_room_competition_votes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_competition_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_competition_votes := IF(@polaris_utf8mb4_bin_room_competition_votes IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_competition_votes` ', @polaris_utf8mb4_bin_room_competition_votes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_competition_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_competitions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_competitions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_competitions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_competitions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_competitions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_competitions := COALESCE(@polaris_utf8mb4_room_competitions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_competitions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_competitions := IF(@polaris_utf8mb4_bin_room_competitions IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_competitions` ', @polaris_utf8mb4_bin_room_competitions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_competitions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_enter_log := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_enter_log'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_enter_log := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_enter_log` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_enter_log'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_enter_log := COALESCE(@polaris_utf8mb4_room_enter_log, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_enter_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_enter_log := IF(@polaris_utf8mb4_bin_room_enter_log IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_enter_log` ', @polaris_utf8mb4_bin_room_enter_log));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_enter_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_furni_wired_variables := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_furni_wired_variables'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_furni_wired_variables := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_furni_wired_variables` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_furni_wired_variables'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_furni_wired_variables := COALESCE(@polaris_utf8mb4_room_furni_wired_variables, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_furni_wired_variables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_furni_wired_variables := IF(@polaris_utf8mb4_bin_room_furni_wired_variables IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_furni_wired_variables` ', @polaris_utf8mb4_bin_room_furni_wired_variables));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_furni_wired_variables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_game_scores := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_game_scores'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_game_scores := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_game_scores` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_game_scores'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_game_scores := COALESCE(@polaris_utf8mb4_room_game_scores, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_game_scores;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_game_scores := IF(@polaris_utf8mb4_bin_room_game_scores IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_game_scores` ', @polaris_utf8mb4_bin_room_game_scores));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_game_scores;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_models := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_models'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_models := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_models` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_models'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_models := COALESCE(@polaris_utf8mb4_room_models, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_models;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_models := IF(@polaris_utf8mb4_bin_room_models IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_models` ', @polaris_utf8mb4_bin_room_models));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_models;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_models_custom := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_models_custom'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_models_custom := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_models_custom` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_models_custom'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_models_custom := COALESCE(@polaris_utf8mb4_room_models_custom, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_models_custom;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_models_custom := IF(@polaris_utf8mb4_bin_room_models_custom IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_models_custom` ', @polaris_utf8mb4_bin_room_models_custom));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_models_custom;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_mutes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_mutes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_mutes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_mutes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_mutes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_mutes := COALESCE(@polaris_utf8mb4_room_mutes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_mutes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_mutes := IF(@polaris_utf8mb4_bin_room_mutes IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_mutes` ', @polaris_utf8mb4_bin_room_mutes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_mutes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_promotions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_promotions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_promotions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_promotions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_promotions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_promotions := COALESCE(@polaris_utf8mb4_room_promotions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_promotions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_promotions := IF(@polaris_utf8mb4_bin_room_promotions IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_promotions` ', @polaris_utf8mb4_bin_room_promotions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_promotions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_raid_incidents := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_raid_incidents'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_raid_incidents := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_raid_incidents` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_raid_incidents'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_raid_incidents := COALESCE(@polaris_utf8mb4_room_raid_incidents, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_raid_incidents;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_raid_incidents := IF(@polaris_utf8mb4_bin_room_raid_incidents IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_raid_incidents` ', @polaris_utf8mb4_bin_room_raid_incidents));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_raid_incidents;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_raid_protection := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_raid_protection'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_raid_protection := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_raid_protection` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_raid_protection'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_raid_protection := COALESCE(@polaris_utf8mb4_room_raid_protection, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_raid_protection;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_raid_protection := IF(@polaris_utf8mb4_bin_room_raid_protection IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_raid_protection` ', @polaris_utf8mb4_bin_room_raid_protection));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_raid_protection;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_rights := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_rights'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_rights := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_rights` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_rights'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_rights := COALESCE(@polaris_utf8mb4_room_rights, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_rights;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_rights := IF(@polaris_utf8mb4_bin_room_rights IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_rights` ', @polaris_utf8mb4_bin_room_rights));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_rights;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_templates := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_templates'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_templates := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_templates` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_templates'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_templates := COALESCE(@polaris_utf8mb4_room_templates, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_templates;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_templates := IF(@polaris_utf8mb4_bin_room_templates IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_templates` ', @polaris_utf8mb4_bin_room_templates));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_templates;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_templates_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_templates_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_templates_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_templates_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_templates_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_templates_items := COALESCE(@polaris_utf8mb4_room_templates_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_templates_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_templates_items := IF(@polaris_utf8mb4_bin_room_templates_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_templates_items` ', @polaris_utf8mb4_bin_room_templates_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_templates_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_trade_log := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_trade_log'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_trade_log := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_trade_log` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_trade_log'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_trade_log := COALESCE(@polaris_utf8mb4_room_trade_log, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_trade_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_trade_log := IF(@polaris_utf8mb4_bin_room_trade_log IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_trade_log` ', @polaris_utf8mb4_bin_room_trade_log));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_trade_log;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_trade_log_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_trade_log_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_trade_log_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_trade_log_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_trade_log_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_trade_log_items := COALESCE(@polaris_utf8mb4_room_trade_log_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_trade_log_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_trade_log_items := IF(@polaris_utf8mb4_bin_room_trade_log_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_trade_log_items` ', @polaris_utf8mb4_bin_room_trade_log_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_trade_log_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_trax := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_trax'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_trax := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_trax` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_trax'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_trax := COALESCE(@polaris_utf8mb4_room_trax, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_trax;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_trax := IF(@polaris_utf8mb4_bin_room_trax IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_trax` ', @polaris_utf8mb4_bin_room_trax));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_trax;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_trax_playlist := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_trax_playlist'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_trax_playlist := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_trax_playlist` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_trax_playlist'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_trax_playlist := COALESCE(@polaris_utf8mb4_room_trax_playlist, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_trax_playlist;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_trax_playlist := IF(@polaris_utf8mb4_bin_room_trax_playlist IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_trax_playlist` ', @polaris_utf8mb4_bin_room_trax_playlist));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_trax_playlist;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_user_wired_variables := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_user_wired_variables'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_user_wired_variables := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_user_wired_variables` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_user_wired_variables'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_user_wired_variables := COALESCE(@polaris_utf8mb4_room_user_wired_variables, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_user_wired_variables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_user_wired_variables := IF(@polaris_utf8mb4_bin_room_user_wired_variables IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_user_wired_variables` ', @polaris_utf8mb4_bin_room_user_wired_variables));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_user_wired_variables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_votes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_votes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_votes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_votes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_votes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_votes := COALESCE(@polaris_utf8mb4_room_votes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_votes := IF(@polaris_utf8mb4_bin_room_votes IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_votes` ', @polaris_utf8mb4_bin_room_votes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_votes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_wired_array_entries := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_wired_array_entries'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_wired_array_entries := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_wired_array_entries` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_wired_array_entries'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_wired_array_entries := COALESCE(@polaris_utf8mb4_room_wired_array_entries, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_wired_array_entries;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_wired_array_entries := IF(@polaris_utf8mb4_bin_room_wired_array_entries IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_wired_array_entries` ', @polaris_utf8mb4_bin_room_wired_array_entries));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_wired_array_entries;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_wired_array_values := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_wired_array_values'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_wired_array_values := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_wired_array_values` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_wired_array_values'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_wired_array_values := COALESCE(@polaris_utf8mb4_room_wired_array_values, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_wired_array_values;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_wired_array_values := IF(@polaris_utf8mb4_bin_room_wired_array_values IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_wired_array_values` ', @polaris_utf8mb4_bin_room_wired_array_values));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_wired_array_values;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_wired_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_wired_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_wired_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_wired_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_wired_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_wired_settings := COALESCE(@polaris_utf8mb4_room_wired_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_wired_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_wired_settings := IF(@polaris_utf8mb4_bin_room_wired_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_wired_settings` ', @polaris_utf8mb4_bin_room_wired_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_wired_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_wired_variables := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_wired_variables'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_wired_variables := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_wired_variables` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_wired_variables'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_wired_variables := COALESCE(@polaris_utf8mb4_room_wired_variables, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_wired_variables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_wired_variables := IF(@polaris_utf8mb4_bin_room_wired_variables IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_wired_variables` ', @polaris_utf8mb4_bin_room_wired_variables));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_wired_variables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_room_wordfilter := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'room_wordfilter'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_room_wordfilter := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `room_wordfilter` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'room_wordfilter'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_room_wordfilter := COALESCE(@polaris_utf8mb4_room_wordfilter, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_room_wordfilter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_room_wordfilter := IF(@polaris_utf8mb4_bin_room_wordfilter IS NULL, 'DO 0', CONCAT('ALTER TABLE `room_wordfilter` ', @polaris_utf8mb4_bin_room_wordfilter));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_room_wordfilter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_rooms := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'rooms'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_rooms := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `rooms` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'rooms'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_rooms := COALESCE(@polaris_utf8mb4_rooms, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_rooms;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_rooms := IF(@polaris_utf8mb4_bin_rooms IS NULL, 'DO 0', CONCAT('ALTER TABLE `rooms` ', @polaris_utf8mb4_bin_rooms));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_rooms;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_sanction_levels := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'sanction_levels'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_sanction_levels := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `sanction_levels` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'sanction_levels'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_sanction_levels := COALESCE(@polaris_utf8mb4_sanction_levels, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_sanction_levels;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_sanction_levels := IF(@polaris_utf8mb4_bin_sanction_levels IS NULL, 'DO 0', CONCAT('ALTER TABLE `sanction_levels` ', @polaris_utf8mb4_bin_sanction_levels));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_sanction_levels;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_sanctions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'sanctions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_sanctions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `sanctions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'sanctions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_sanctions := COALESCE(@polaris_utf8mb4_sanctions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_sanctions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_sanctions := IF(@polaris_utf8mb4_bin_sanctions IS NULL, 'DO 0', CONCAT('ALTER TABLE `sanctions` ', @polaris_utf8mb4_bin_sanctions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_sanctions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_session_recovery_tickets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'session_recovery_tickets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_session_recovery_tickets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `session_recovery_tickets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'session_recovery_tickets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_session_recovery_tickets := COALESCE(@polaris_utf8mb4_session_recovery_tickets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_session_recovery_tickets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_session_recovery_tickets := IF(@polaris_utf8mb4_bin_session_recovery_tickets IS NULL, 'DO 0', CONCAT('ALTER TABLE `session_recovery_tickets` ', @polaris_utf8mb4_bin_session_recovery_tickets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_session_recovery_tickets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_snowwar_arenas := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'snowwar_arenas'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_snowwar_arenas := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `snowwar_arenas` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'snowwar_arenas'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_snowwar_arenas := COALESCE(@polaris_utf8mb4_snowwar_arenas, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_snowwar_arenas;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_snowwar_arenas := IF(@polaris_utf8mb4_bin_snowwar_arenas IS NULL, 'DO 0', CONCAT('ALTER TABLE `snowwar_arenas` ', @polaris_utf8mb4_bin_snowwar_arenas));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_snowwar_arenas;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_snowwar_game_tokens := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'snowwar_game_tokens'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_snowwar_game_tokens := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `snowwar_game_tokens` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'snowwar_game_tokens'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_snowwar_game_tokens := COALESCE(@polaris_utf8mb4_snowwar_game_tokens, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_snowwar_game_tokens;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_snowwar_game_tokens := IF(@polaris_utf8mb4_bin_snowwar_game_tokens IS NULL, 'DO 0', CONCAT('ALTER TABLE `snowwar_game_tokens` ', @polaris_utf8mb4_bin_snowwar_game_tokens));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_snowwar_game_tokens;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_snowwar_scores := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'snowwar_scores'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_snowwar_scores := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `snowwar_scores` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'snowwar_scores'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_snowwar_scores := COALESCE(@polaris_utf8mb4_snowwar_scores, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_snowwar_scores;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_snowwar_scores := IF(@polaris_utf8mb4_bin_snowwar_scores IS NULL, 'DO 0', CONCAT('ALTER TABLE `snowwar_scores` ', @polaris_utf8mb4_bin_snowwar_scores));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_snowwar_scores;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_snowwar_token_offers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'snowwar_token_offers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_snowwar_token_offers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `snowwar_token_offers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'snowwar_token_offers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_snowwar_token_offers := COALESCE(@polaris_utf8mb4_snowwar_token_offers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_snowwar_token_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_snowwar_token_offers := IF(@polaris_utf8mb4_bin_snowwar_token_offers IS NULL, 'DO 0', CONCAT('ALTER TABLE `snowwar_token_offers` ', @polaris_utf8mb4_bin_snowwar_token_offers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_snowwar_token_offers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_soundboard_sounds := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'soundboard_sounds'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_soundboard_sounds := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `soundboard_sounds` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'soundboard_sounds'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_soundboard_sounds := COALESCE(@polaris_utf8mb4_soundboard_sounds, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_soundboard_sounds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_soundboard_sounds := IF(@polaris_utf8mb4_bin_soundboard_sounds IS NULL, 'DO 0', CONCAT('ALTER TABLE `soundboard_sounds` ', @polaris_utf8mb4_bin_soundboard_sounds));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_soundboard_sounds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_soundtracks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'soundtracks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_soundtracks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `soundtracks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'soundtracks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_soundtracks := COALESCE(@polaris_utf8mb4_soundtracks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_soundtracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_soundtracks := IF(@polaris_utf8mb4_bin_soundtracks IS NULL, 'DO 0', CONCAT('ALTER TABLE `soundtracks` ', @polaris_utf8mb4_bin_soundtracks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_soundtracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_special_enables := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'special_enables'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_special_enables := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `special_enables` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'special_enables'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_special_enables := COALESCE(@polaris_utf8mb4_special_enables, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_special_enables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_special_enables := IF(@polaris_utf8mb4_bin_special_enables IS NULL, 'DO 0', CONCAT('ALTER TABLE `special_enables` ', @polaris_utf8mb4_bin_special_enables));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_special_enables;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_special_items_free_claim_choices := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'special_items_free_claim_choices'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_special_items_free_claim_choices := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `special_items_free_claim_choices` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'special_items_free_claim_choices'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_special_items_free_claim_choices := COALESCE(@polaris_utf8mb4_special_items_free_claim_choices, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_special_items_free_claim_choices;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_special_items_free_claim_choices := IF(@polaris_utf8mb4_bin_special_items_free_claim_choices IS NULL, 'DO 0', CONCAT('ALTER TABLE `special_items_free_claim_choices` ', @polaris_utf8mb4_bin_special_items_free_claim_choices));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_special_items_free_claim_choices;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_special_items_free_claims := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'special_items_free_claims'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_special_items_free_claims := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `special_items_free_claims` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'special_items_free_claims'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_special_items_free_claims := COALESCE(@polaris_utf8mb4_special_items_free_claims, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_special_items_free_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_special_items_free_claims := IF(@polaris_utf8mb4_bin_special_items_free_claims IS NULL, 'DO 0', CONCAT('ALTER TABLE `special_items_free_claims` ', @polaris_utf8mb4_bin_special_items_free_claims));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_special_items_free_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_support_cfh_categories := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'support_cfh_categories'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_support_cfh_categories := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `support_cfh_categories` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'support_cfh_categories'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_support_cfh_categories := COALESCE(@polaris_utf8mb4_support_cfh_categories, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_support_cfh_categories;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_support_cfh_categories := IF(@polaris_utf8mb4_bin_support_cfh_categories IS NULL, 'DO 0', CONCAT('ALTER TABLE `support_cfh_categories` ', @polaris_utf8mb4_bin_support_cfh_categories));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_support_cfh_categories;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_support_cfh_topics := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'support_cfh_topics'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_support_cfh_topics := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `support_cfh_topics` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'support_cfh_topics'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_support_cfh_topics := COALESCE(@polaris_utf8mb4_support_cfh_topics, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_support_cfh_topics;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_support_cfh_topics := IF(@polaris_utf8mb4_bin_support_cfh_topics IS NULL, 'DO 0', CONCAT('ALTER TABLE `support_cfh_topics` ', @polaris_utf8mb4_bin_support_cfh_topics));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_support_cfh_topics;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_support_issue_categories := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'support_issue_categories'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_support_issue_categories := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `support_issue_categories` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'support_issue_categories'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_support_issue_categories := COALESCE(@polaris_utf8mb4_support_issue_categories, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_support_issue_categories;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_support_issue_categories := IF(@polaris_utf8mb4_bin_support_issue_categories IS NULL, 'DO 0', CONCAT('ALTER TABLE `support_issue_categories` ', @polaris_utf8mb4_bin_support_issue_categories));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_support_issue_categories;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_support_issue_presets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'support_issue_presets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_support_issue_presets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `support_issue_presets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'support_issue_presets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_support_issue_presets := COALESCE(@polaris_utf8mb4_support_issue_presets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_support_issue_presets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_support_issue_presets := IF(@polaris_utf8mb4_bin_support_issue_presets IS NULL, 'DO 0', CONCAT('ALTER TABLE `support_issue_presets` ', @polaris_utf8mb4_bin_support_issue_presets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_support_issue_presets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_support_presets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'support_presets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_support_presets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `support_presets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'support_presets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_support_presets := COALESCE(@polaris_utf8mb4_support_presets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_support_presets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_support_presets := IF(@polaris_utf8mb4_bin_support_presets IS NULL, 'DO 0', CONCAT('ALTER TABLE `support_presets` ', @polaris_utf8mb4_bin_support_presets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_support_presets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_support_tickets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'support_tickets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_support_tickets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `support_tickets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'support_tickets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_support_tickets := COALESCE(@polaris_utf8mb4_support_tickets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_support_tickets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_support_tickets := IF(@polaris_utf8mb4_bin_support_tickets IS NULL, 'DO 0', CONCAT('ALTER TABLE `support_tickets` ', @polaris_utf8mb4_bin_support_tickets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_support_tickets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_trax_playlist := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'trax_playlist'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_trax_playlist := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `trax_playlist` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'trax_playlist'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_trax_playlist := COALESCE(@polaris_utf8mb4_trax_playlist, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_trax_playlist;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_trax_playlist := IF(@polaris_utf8mb4_bin_trax_playlist IS NULL, 'DO 0', CONCAT('ALTER TABLE `trax_playlist` ', @polaris_utf8mb4_bin_trax_playlist));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_trax_playlist;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_treasure_hunt_finds := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'treasure_hunt_finds'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_treasure_hunt_finds := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `treasure_hunt_finds` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'treasure_hunt_finds'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_treasure_hunt_finds := COALESCE(@polaris_utf8mb4_treasure_hunt_finds, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_treasure_hunt_finds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_treasure_hunt_finds := IF(@polaris_utf8mb4_bin_treasure_hunt_finds IS NULL, 'DO 0', CONCAT('ALTER TABLE `treasure_hunt_finds` ', @polaris_utf8mb4_bin_treasure_hunt_finds));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_treasure_hunt_finds;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_treasure_hunt_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'treasure_hunt_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_treasure_hunt_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `treasure_hunt_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'treasure_hunt_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_treasure_hunt_items := COALESCE(@polaris_utf8mb4_treasure_hunt_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_treasure_hunt_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_treasure_hunt_items := IF(@polaris_utf8mb4_bin_treasure_hunt_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `treasure_hunt_items` ', @polaris_utf8mb4_bin_treasure_hunt_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_treasure_hunt_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_treasure_hunt_progress := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'treasure_hunt_progress'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_treasure_hunt_progress := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `treasure_hunt_progress` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'treasure_hunt_progress'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_treasure_hunt_progress := COALESCE(@polaris_utf8mb4_treasure_hunt_progress, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_treasure_hunt_progress;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_treasure_hunt_progress := IF(@polaris_utf8mb4_bin_treasure_hunt_progress IS NULL, 'DO 0', CONCAT('ALTER TABLE `treasure_hunt_progress` ', @polaris_utf8mb4_bin_treasure_hunt_progress));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_treasure_hunt_progress;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_treasure_hunts := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'treasure_hunts'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_treasure_hunts := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `treasure_hunts` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'treasure_hunts'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_treasure_hunts := COALESCE(@polaris_utf8mb4_treasure_hunts, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_treasure_hunts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_treasure_hunts := IF(@polaris_utf8mb4_bin_treasure_hunts IS NULL, 'DO 0', CONCAT('ALTER TABLE `treasure_hunts` ', @polaris_utf8mb4_bin_treasure_hunts));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_treasure_hunts;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_ui_news := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'ui_news'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_ui_news := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `ui_news` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'ui_news'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_ui_news := COALESCE(@polaris_utf8mb4_ui_news, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_ui_news;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_ui_news := IF(@polaris_utf8mb4_bin_ui_news IS NULL, 'DO 0', CONCAT('ALTER TABLE `ui_news` ', @polaris_utf8mb4_bin_ui_news));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_ui_news;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_cautions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_cautions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_cautions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_cautions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_cautions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_cautions := COALESCE(@polaris_utf8mb4_user_cautions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_cautions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_cautions := IF(@polaris_utf8mb4_bin_user_cautions IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_cautions` ', @polaris_utf8mb4_bin_user_cautions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_cautions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_custom_badge := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_custom_badge'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_custom_badge := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_custom_badge` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_custom_badge'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_custom_badge := COALESCE(@polaris_utf8mb4_user_custom_badge, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_custom_badge;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_custom_badge := IF(@polaris_utf8mb4_bin_user_custom_badge IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_custom_badge` ', @polaris_utf8mb4_bin_user_custom_badge));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_custom_badge;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_nick_icons := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_nick_icons'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_nick_icons := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_nick_icons` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_nick_icons'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_nick_icons := COALESCE(@polaris_utf8mb4_user_nick_icons, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_nick_icons;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_nick_icons := IF(@polaris_utf8mb4_bin_user_nick_icons IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_nick_icons` ', @polaris_utf8mb4_bin_user_nick_icons));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_nick_icons;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_permission_overrides := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_permission_overrides'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_permission_overrides := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_permission_overrides` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_permission_overrides'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_permission_overrides := COALESCE(@polaris_utf8mb4_user_permission_overrides, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_permission_overrides;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_permission_overrides := IF(@polaris_utf8mb4_bin_user_permission_overrides IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_permission_overrides` ', @polaris_utf8mb4_bin_user_permission_overrides));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_permission_overrides;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_prefixes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_prefixes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_prefixes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_prefixes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_prefixes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_prefixes := COALESCE(@polaris_utf8mb4_user_prefixes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_prefixes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_prefixes := IF(@polaris_utf8mb4_bin_user_prefixes IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_prefixes` ', @polaris_utf8mb4_bin_user_prefixes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_prefixes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_temporary_ranks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_temporary_ranks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_temporary_ranks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_temporary_ranks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_temporary_ranks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_temporary_ranks := COALESCE(@polaris_utf8mb4_user_temporary_ranks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_temporary_ranks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_temporary_ranks := IF(@polaris_utf8mb4_bin_user_temporary_ranks IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_temporary_ranks` ', @polaris_utf8mb4_bin_user_temporary_ranks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_temporary_ranks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_visual_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_visual_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_visual_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_visual_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_visual_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_visual_settings := COALESCE(@polaris_utf8mb4_user_visual_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_visual_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_visual_settings := IF(@polaris_utf8mb4_bin_user_visual_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_visual_settings` ', @polaris_utf8mb4_bin_user_visual_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_visual_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_user_window_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'user_window_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_user_window_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `user_window_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'user_window_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_user_window_settings := COALESCE(@polaris_utf8mb4_user_window_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_user_window_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_user_window_settings := IF(@polaris_utf8mb4_bin_user_window_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `user_window_settings` ', @polaris_utf8mb4_bin_user_window_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_user_window_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users := COALESCE(@polaris_utf8mb4_users, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users := IF(@polaris_utf8mb4_bin_users IS NULL, 'DO 0', CONCAT('ALTER TABLE `users` ', @polaris_utf8mb4_bin_users));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_achievements := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_achievements'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_achievements := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_achievements` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_achievements'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_achievements := COALESCE(@polaris_utf8mb4_users_achievements, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_achievements;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_achievements := IF(@polaris_utf8mb4_bin_users_achievements IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_achievements` ', @polaris_utf8mb4_bin_users_achievements));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_achievements;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_achievements_queue := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_achievements_queue'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_achievements_queue := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_achievements_queue` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_achievements_queue'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_achievements_queue := COALESCE(@polaris_utf8mb4_users_achievements_queue, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_achievements_queue;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_achievements_queue := IF(@polaris_utf8mb4_bin_users_achievements_queue IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_achievements_queue` ', @polaris_utf8mb4_bin_users_achievements_queue));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_achievements_queue;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_badges := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_badges'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_badges := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_badges` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_badges'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_badges := COALESCE(@polaris_utf8mb4_users_badges, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_badges;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_badges := IF(@polaris_utf8mb4_bin_users_badges IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_badges` ', @polaris_utf8mb4_bin_users_badges));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_badges;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_blocked := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_blocked'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_blocked := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_blocked` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_blocked'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_blocked := COALESCE(@polaris_utf8mb4_users_blocked, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_blocked;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_blocked := IF(@polaris_utf8mb4_bin_users_blocked IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_blocked` ', @polaris_utf8mb4_bin_users_blocked));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_blocked;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_catalog_new_additions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_catalog_new_additions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_catalog_new_additions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_catalog_new_additions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_catalog_new_additions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_catalog_new_additions := COALESCE(@polaris_utf8mb4_users_catalog_new_additions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_catalog_new_additions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_catalog_new_additions := IF(@polaris_utf8mb4_bin_users_catalog_new_additions IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_catalog_new_additions` ', @polaris_utf8mb4_bin_users_catalog_new_additions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_catalog_new_additions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_chat_styles := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_chat_styles'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_chat_styles := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_chat_styles` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_chat_styles'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_chat_styles := COALESCE(@polaris_utf8mb4_users_chat_styles, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_chat_styles;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_chat_styles := IF(@polaris_utf8mb4_bin_users_chat_styles IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_chat_styles` ', @polaris_utf8mb4_bin_users_chat_styles));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_chat_styles;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_clothing := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_clothing'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_clothing := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_clothing` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_clothing'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_clothing := COALESCE(@polaris_utf8mb4_users_clothing, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_clothing;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_clothing := IF(@polaris_utf8mb4_bin_users_clothing IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_clothing` ', @polaris_utf8mb4_bin_users_clothing));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_clothing;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_collectible_claims := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_collectible_claims'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_collectible_claims := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_collectible_claims` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_collectible_claims'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_collectible_claims := COALESCE(@polaris_utf8mb4_users_collectible_claims, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_collectible_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_collectible_claims := IF(@polaris_utf8mb4_bin_users_collectible_claims IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_collectible_claims` ', @polaris_utf8mb4_bin_users_collectible_claims));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_collectible_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_collectible_outfits := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_collectible_outfits'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_collectible_outfits := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_collectible_outfits` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_collectible_outfits'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_collectible_outfits := COALESCE(@polaris_utf8mb4_users_collectible_outfits, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_collectible_outfits;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_collectible_outfits := IF(@polaris_utf8mb4_bin_users_collectible_outfits IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_collectible_outfits` ', @polaris_utf8mb4_bin_users_collectible_outfits));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_collectible_outfits;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_collectibles := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_collectibles'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_collectibles := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_collectibles` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_collectibles'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_collectibles := COALESCE(@polaris_utf8mb4_users_collectibles, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_collectibles;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_collectibles := IF(@polaris_utf8mb4_bin_users_collectibles IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_collectibles` ', @polaris_utf8mb4_bin_users_collectibles));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_collectibles;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_collector_stats := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_collector_stats'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_collector_stats := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_collector_stats` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_collector_stats'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_collector_stats := COALESCE(@polaris_utf8mb4_users_collector_stats, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_collector_stats;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_collector_stats := IF(@polaris_utf8mb4_bin_users_collector_stats IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_collector_stats` ', @polaris_utf8mb4_bin_users_collector_stats));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_collector_stats;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_currency := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_currency'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_currency := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_currency` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_currency'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_currency := COALESCE(@polaris_utf8mb4_users_currency, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_currency;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_currency := IF(@polaris_utf8mb4_bin_users_currency IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_currency` ', @polaris_utf8mb4_bin_users_currency));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_currency;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_custom_badge_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_custom_badge_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_custom_badge_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_custom_badge_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_custom_badge_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_custom_badge_settings := COALESCE(@polaris_utf8mb4_users_custom_badge_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_custom_badge_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_custom_badge_settings := IF(@polaris_utf8mb4_bin_users_custom_badge_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_custom_badge_settings` ', @polaris_utf8mb4_bin_users_custom_badge_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_custom_badge_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_daily_tasks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_daily_tasks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_daily_tasks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_daily_tasks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_daily_tasks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_daily_tasks := COALESCE(@polaris_utf8mb4_users_daily_tasks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_daily_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_daily_tasks := IF(@polaris_utf8mb4_bin_users_daily_tasks IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_daily_tasks` ', @polaris_utf8mb4_bin_users_daily_tasks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_daily_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_discord_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_discord_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_discord_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_discord_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_discord_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_discord_settings := COALESCE(@polaris_utf8mb4_users_discord_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_discord_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_discord_settings := IF(@polaris_utf8mb4_bin_users_discord_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_discord_settings` ', @polaris_utf8mb4_bin_users_discord_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_discord_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_earnings_claims := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_earnings_claims'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_earnings_claims := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_earnings_claims` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_earnings_claims'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_earnings_claims := COALESCE(@polaris_utf8mb4_users_earnings_claims, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_earnings_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_earnings_claims := IF(@polaris_utf8mb4_bin_users_earnings_claims IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_earnings_claims` ', @polaris_utf8mb4_bin_users_earnings_claims));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_earnings_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_effects := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_effects'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_effects := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_effects` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_effects'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_effects := COALESCE(@polaris_utf8mb4_users_effects, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_effects;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_effects := IF(@polaris_utf8mb4_bin_users_effects IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_effects` ', @polaris_utf8mb4_bin_users_effects));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_effects;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_favorite_rooms := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_favorite_rooms'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_favorite_rooms := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_favorite_rooms` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_favorite_rooms'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_favorite_rooms := COALESCE(@polaris_utf8mb4_users_favorite_rooms, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_favorite_rooms;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_favorite_rooms := IF(@polaris_utf8mb4_bin_users_favorite_rooms IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_favorite_rooms` ', @polaris_utf8mb4_bin_users_favorite_rooms));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_favorite_rooms;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_first_login_setup := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_first_login_setup'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_first_login_setup := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_first_login_setup` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_first_login_setup'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_first_login_setup := COALESCE(@polaris_utf8mb4_users_first_login_setup, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_first_login_setup;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_first_login_setup := IF(@polaris_utf8mb4_bin_users_first_login_setup IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_first_login_setup` ', @polaris_utf8mb4_bin_users_first_login_setup));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_first_login_setup;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_habbicons := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_habbicons'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_habbicons := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_habbicons` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_habbicons'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_habbicons := COALESCE(@polaris_utf8mb4_users_habbicons, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_habbicons;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_habbicons := IF(@polaris_utf8mb4_bin_users_habbicons IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_habbicons` ', @polaris_utf8mb4_bin_users_habbicons));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_habbicons;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_ignored := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_ignored'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_ignored := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_ignored` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_ignored'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_ignored := COALESCE(@polaris_utf8mb4_users_ignored, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_ignored;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_ignored := IF(@polaris_utf8mb4_bin_users_ignored IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_ignored` ', @polaris_utf8mb4_bin_users_ignored));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_ignored;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_marketplace_tokens := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_marketplace_tokens'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_marketplace_tokens := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_marketplace_tokens` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_marketplace_tokens'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_marketplace_tokens := COALESCE(@polaris_utf8mb4_users_marketplace_tokens, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_marketplace_tokens;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_marketplace_tokens := IF(@polaris_utf8mb4_bin_users_marketplace_tokens IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_marketplace_tokens` ', @polaris_utf8mb4_bin_users_marketplace_tokens));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_marketplace_tokens;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_navigator_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_navigator_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_navigator_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_navigator_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_navigator_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_navigator_settings := COALESCE(@polaris_utf8mb4_users_navigator_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_navigator_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_navigator_settings := IF(@polaris_utf8mb4_bin_users_navigator_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_navigator_settings` ', @polaris_utf8mb4_bin_users_navigator_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_navigator_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_pets := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_pets'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_pets := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_pets` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_pets'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_pets := COALESCE(@polaris_utf8mb4_users_pets, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_pets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_pets := IF(@polaris_utf8mb4_bin_users_pets IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_pets` ', @polaris_utf8mb4_bin_users_pets));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_pets;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_profile_images := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_profile_images'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_profile_images := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_profile_images` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_profile_images'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_profile_images := COALESCE(@polaris_utf8mb4_users_profile_images, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_profile_images;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_profile_images := IF(@polaris_utf8mb4_bin_users_profile_images IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_profile_images` ', @polaris_utf8mb4_bin_users_profile_images));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_profile_images;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_quests := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_quests'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_quests := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_quests` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_quests'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_quests := COALESCE(@polaris_utf8mb4_users_quests, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_quests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_quests := IF(@polaris_utf8mb4_bin_users_quests IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_quests` ', @polaris_utf8mb4_bin_users_quests));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_quests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_recipes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_recipes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_recipes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_recipes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_recipes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_recipes := COALESCE(@polaris_utf8mb4_users_recipes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_recipes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_recipes := IF(@polaris_utf8mb4_bin_users_recipes IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_recipes` ', @polaris_utf8mb4_bin_users_recipes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_recipes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_remember_families := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_remember_families'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_remember_families := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_remember_families` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_remember_families'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_remember_families := COALESCE(@polaris_utf8mb4_users_remember_families, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_remember_families;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_remember_families := IF(@polaris_utf8mb4_bin_users_remember_families IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_remember_families` ', @polaris_utf8mb4_bin_users_remember_families));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_remember_families;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_reward_track_prizes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_reward_track_prizes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_reward_track_prizes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_reward_track_prizes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_reward_track_prizes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_reward_track_prizes := COALESCE(@polaris_utf8mb4_users_reward_track_prizes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_reward_track_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_reward_track_prizes := IF(@polaris_utf8mb4_bin_users_reward_track_prizes IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_reward_track_prizes` ', @polaris_utf8mb4_bin_users_reward_track_prizes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_reward_track_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_reward_track_tasks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_reward_track_tasks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_reward_track_tasks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_reward_track_tasks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_reward_track_tasks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_reward_track_tasks := COALESCE(@polaris_utf8mb4_users_reward_track_tasks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_reward_track_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_reward_track_tasks := IF(@polaris_utf8mb4_bin_users_reward_track_tasks IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_reward_track_tasks` ', @polaris_utf8mb4_bin_users_reward_track_tasks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_reward_track_tasks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_reward_tracks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_reward_tracks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_reward_tracks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_reward_tracks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_reward_tracks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_reward_tracks := COALESCE(@polaris_utf8mb4_users_reward_tracks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_reward_tracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_reward_tracks := IF(@polaris_utf8mb4_bin_users_reward_tracks IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_reward_tracks` ', @polaris_utf8mb4_bin_users_reward_tracks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_reward_tracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_saved_searches := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_saved_searches'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_saved_searches := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_saved_searches` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_saved_searches'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_saved_searches := COALESCE(@polaris_utf8mb4_users_saved_searches, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_saved_searches;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_saved_searches := IF(@polaris_utf8mb4_bin_users_saved_searches IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_saved_searches` ', @polaris_utf8mb4_bin_users_saved_searches));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_saved_searches;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_settings := COALESCE(@polaris_utf8mb4_users_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_settings := IF(@polaris_utf8mb4_bin_users_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_settings` ', @polaris_utf8mb4_bin_users_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_soundtracks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_soundtracks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_soundtracks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_soundtracks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_soundtracks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_soundtracks := COALESCE(@polaris_utf8mb4_users_soundtracks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_soundtracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_soundtracks := IF(@polaris_utf8mb4_bin_users_soundtracks IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_soundtracks` ', @polaris_utf8mb4_bin_users_soundtracks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_soundtracks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_special_item_claims := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_special_item_claims'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_special_item_claims := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_special_item_claims` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_special_item_claims'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_special_item_claims := COALESCE(@polaris_utf8mb4_users_special_item_claims, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_special_item_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_special_item_claims := IF(@polaris_utf8mb4_bin_users_special_item_claims IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_special_item_claims` ', @polaris_utf8mb4_bin_users_special_item_claims));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_special_item_claims;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_subscriptions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_subscriptions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_subscriptions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_subscriptions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_subscriptions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_subscriptions := COALESCE(@polaris_utf8mb4_users_subscriptions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_subscriptions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_subscriptions := IF(@polaris_utf8mb4_bin_users_subscriptions IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_subscriptions` ', @polaris_utf8mb4_bin_users_subscriptions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_subscriptions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_target_offer_purchases := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_target_offer_purchases'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_target_offer_purchases := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_target_offer_purchases` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_target_offer_purchases'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_target_offer_purchases := COALESCE(@polaris_utf8mb4_users_target_offer_purchases, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_target_offer_purchases;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_target_offer_purchases := IF(@polaris_utf8mb4_bin_users_target_offer_purchases IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_target_offer_purchases` ', @polaris_utf8mb4_bin_users_target_offer_purchases));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_target_offer_purchases;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_wardrobe := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_wardrobe'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_wardrobe := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_wardrobe` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_wardrobe'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_wardrobe := COALESCE(@polaris_utf8mb4_users_wardrobe, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_wardrobe;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_wardrobe := IF(@polaris_utf8mb4_bin_users_wardrobe IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_wardrobe` ', @polaris_utf8mb4_bin_users_wardrobe));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_wardrobe;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_wired_earnings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_wired_earnings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_wired_earnings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_wired_earnings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_wired_earnings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_wired_earnings := COALESCE(@polaris_utf8mb4_users_wired_earnings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_wired_earnings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_wired_earnings := IF(@polaris_utf8mb4_bin_users_wired_earnings IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_wired_earnings` ', @polaris_utf8mb4_bin_users_wired_earnings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_wired_earnings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_users_wordfilter := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'users_wordfilter'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_users_wordfilter := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `users_wordfilter` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'users_wordfilter'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_users_wordfilter := COALESCE(@polaris_utf8mb4_users_wordfilter, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_users_wordfilter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_users_wordfilter := IF(@polaris_utf8mb4_bin_users_wordfilter IS NULL, 'DO 0', CONCAT('ALTER TABLE `users_wordfilter` ', @polaris_utf8mb4_bin_users_wordfilter));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_users_wordfilter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_voucher_history := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'voucher_history'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_voucher_history := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `voucher_history` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'voucher_history'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_voucher_history := COALESCE(@polaris_utf8mb4_voucher_history, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_voucher_history;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_voucher_history := IF(@polaris_utf8mb4_bin_voucher_history IS NULL, 'DO 0', CONCAT('ALTER TABLE `voucher_history` ', @polaris_utf8mb4_bin_voucher_history));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_voucher_history;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_vouchers := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'vouchers'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_vouchers := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `vouchers` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'vouchers'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_vouchers := COALESCE(@polaris_utf8mb4_vouchers, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_vouchers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_vouchers := IF(@polaris_utf8mb4_bin_vouchers IS NULL, 'DO 0', CONCAT('ALTER TABLE `vouchers` ', @polaris_utf8mb4_bin_vouchers));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_vouchers;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wheel_prizes := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wheel_prizes'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wheel_prizes := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wheel_prizes` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wheel_prizes'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wheel_prizes := COALESCE(@polaris_utf8mb4_wheel_prizes, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wheel_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wheel_prizes := IF(@polaris_utf8mb4_bin_wheel_prizes IS NULL, 'DO 0', CONCAT('ALTER TABLE `wheel_prizes` ', @polaris_utf8mb4_bin_wheel_prizes));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wheel_prizes;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wheel_recent_wins := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wheel_recent_wins'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wheel_recent_wins := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wheel_recent_wins` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wheel_recent_wins'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wheel_recent_wins := COALESCE(@polaris_utf8mb4_wheel_recent_wins, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wheel_recent_wins;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wheel_recent_wins := IF(@polaris_utf8mb4_bin_wheel_recent_wins IS NULL, 'DO 0', CONCAT('ALTER TABLE `wheel_recent_wins` ', @polaris_utf8mb4_bin_wheel_recent_wins));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wheel_recent_wins;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wheel_user_state := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wheel_user_state'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wheel_user_state := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wheel_user_state` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wheel_user_state'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wheel_user_state := COALESCE(@polaris_utf8mb4_wheel_user_state, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wheel_user_state;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wheel_user_state := IF(@polaris_utf8mb4_bin_wheel_user_state IS NULL, 'DO 0', CONCAT('ALTER TABLE `wheel_user_state` ', @polaris_utf8mb4_bin_wheel_user_state));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wheel_user_state;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_chest_items := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_chest_items'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_chest_items := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_chest_items` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_chest_items'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_chest_items := COALESCE(@polaris_utf8mb4_wired_chest_items, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_chest_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_chest_items := IF(@polaris_utf8mb4_bin_wired_chest_items IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_chest_items` ', @polaris_utf8mb4_bin_wired_chest_items));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_chest_items;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_chest_transactions := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_chest_transactions'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_chest_transactions := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_chest_transactions` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_chest_transactions'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_chest_transactions := COALESCE(@polaris_utf8mb4_wired_chest_transactions, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_chest_transactions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_chest_transactions := IF(@polaris_utf8mb4_bin_wired_chest_transactions IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_chest_transactions` ', @polaris_utf8mb4_bin_wired_chest_transactions));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_chest_transactions;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_chests := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_chests'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_chests := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_chests` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_chests'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_chests := COALESCE(@polaris_utf8mb4_wired_chests, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_chests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_chests := IF(@polaris_utf8mb4_bin_wired_chests IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_chests` ', @polaris_utf8mb4_bin_wired_chests));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_chests;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_emulator_settings := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_emulator_settings'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_emulator_settings := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_emulator_settings` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_emulator_settings'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_emulator_settings := COALESCE(@polaris_utf8mb4_wired_emulator_settings, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_emulator_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_emulator_settings := IF(@polaris_utf8mb4_bin_wired_emulator_settings IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_emulator_settings` ', @polaris_utf8mb4_bin_wired_emulator_settings));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_emulator_settings;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_link_endpoints := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_link_endpoints'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_link_endpoints := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_link_endpoints` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_link_endpoints'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_link_endpoints := COALESCE(@polaris_utf8mb4_wired_link_endpoints, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_link_endpoints;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_link_endpoints := IF(@polaris_utf8mb4_bin_wired_link_endpoints IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_link_endpoints` ', @polaris_utf8mb4_bin_wired_link_endpoints));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_link_endpoints;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_link_networks := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_link_networks'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_link_networks := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_link_networks` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_link_networks'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_link_networks := COALESCE(@polaris_utf8mb4_wired_link_networks, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_link_networks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_link_networks := IF(@polaris_utf8mb4_bin_wired_link_networks IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_link_networks` ', @polaris_utf8mb4_bin_wired_link_networks));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_link_networks;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wired_rewards_given := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wired_rewards_given'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wired_rewards_given := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wired_rewards_given` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wired_rewards_given'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wired_rewards_given := COALESCE(@polaris_utf8mb4_wired_rewards_given, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wired_rewards_given;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wired_rewards_given := IF(@polaris_utf8mb4_bin_wired_rewards_given IS NULL, 'DO 0', CONCAT('ALTER TABLE `wired_rewards_given` ', @polaris_utf8mb4_bin_wired_rewards_given));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wired_rewards_given;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_wordfilter := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'wordfilter'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_wordfilter := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `wordfilter` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'wordfilter'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_wordfilter := COALESCE(@polaris_utf8mb4_wordfilter, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_wordfilter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_wordfilter := IF(@polaris_utf8mb4_bin_wordfilter IS NULL, 'DO 0', CONCAT('ALTER TABLE `wordfilter` ', @polaris_utf8mb4_bin_wordfilter));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_wordfilter;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;

SET @polaris_utf8mb4_bin_youtube_playlists := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` ', c.COLUMN_TYPE, ' CHARACTER SET utf8mb4 COLLATE utf8mb4_bin',
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)),
            IF(c.COLUMN_COMMENT = '', '', CONCAT(' COMMENT ', QUOTE(c.COLUMN_COMMENT))))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    JOIN information_schema.TABLES t
      ON t.TABLE_SCHEMA = c.TABLE_SCHEMA AND t.TABLE_NAME = c.TABLE_NAME
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'youtube_playlists'
      AND c.COLLATION_NAME LIKE '%\_bin'
      AND c.CHARACTER_SET_NAME <> 'utf8mb4'
      AND t.TABLE_COLLATION NOT LIKE '%\_bin'
);
SET @polaris_utf8mb4_youtube_playlists := (
    SELECT IF(
        t.TABLE_COLLATION NOT LIKE 'utf8mb4\_%'
            OR EXISTS (
                SELECT 1
                FROM information_schema.COLUMNS c
                WHERE c.TABLE_SCHEMA = t.TABLE_SCHEMA
                  AND c.TABLE_NAME = t.TABLE_NAME
                  AND c.CHARACTER_SET_NAME IS NOT NULL
                  AND c.CHARACTER_SET_NAME <> 'utf8mb4'),
        CONCAT(
            'ALTER TABLE `youtube_playlists` ',
            IF(t.ENGINE = 'InnoDB', 'ROW_FORMAT=DYNAMIC, ', ''),
            'CONVERT TO CHARACTER SET utf8mb4 COLLATE ',
            IF(t.TABLE_COLLATION LIKE '%\_bin', 'utf8mb4_bin', 'utf8mb4_unicode_ci')),
        'DO 0')
    FROM information_schema.TABLES t
    WHERE t.TABLE_SCHEMA = DATABASE()
      AND t.TABLE_NAME = 'youtube_playlists'
      AND t.TABLE_TYPE = 'BASE TABLE'
);
SET @polaris_utf8mb4_youtube_playlists := COALESCE(@polaris_utf8mb4_youtube_playlists, 'DO 0');
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_youtube_playlists;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
SET @polaris_utf8mb4_bin_youtube_playlists := IF(@polaris_utf8mb4_bin_youtube_playlists IS NULL, 'DO 0', CONCAT('ALTER TABLE `youtube_playlists` ', @polaris_utf8mb4_bin_youtube_playlists));
PREPARE polaris_utf8mb4_stmt FROM @polaris_utf8mb4_bin_youtube_playlists;
EXECUTE polaris_utf8mb4_stmt;
DEALLOCATE PREPARE polaris_utf8mb4_stmt;
