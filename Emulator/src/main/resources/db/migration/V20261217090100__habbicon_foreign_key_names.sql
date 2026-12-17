-- The habbicon foreign keys were declared without a name. MariaDB 12 names an unnamed key `1`, in both
-- habbicons and users_habbicons, and a dump with two constraints of the same name does not restore on
-- MariaDB 10.x / 11.x or MySQL (errno 121). Older servers named them habbicons_ibfk_1 / users_habbicons_ibfk_1.
-- Whatever the current name is, each key is replaced by one with a fixed name.

SET @polaris_habbicon_fk := (
    SELECT CONSTRAINT_NAME
    FROM information_schema.REFERENTIAL_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = 'habbicons'
      AND REFERENCED_TABLE_NAME = 'habbicon_collections'
    LIMIT 1
);
SET @polaris_habbicon_fk_sql := IF(
    @polaris_habbicon_fk IS NULL OR @polaris_habbicon_fk = 'fk_habbicons_collection',
    'DO 0',
    CONCAT('ALTER TABLE `habbicons` DROP FOREIGN KEY `', REPLACE(@polaris_habbicon_fk, '`', '``'), '`')
);
PREPARE polaris_habbicon_fk_stmt FROM @polaris_habbicon_fk_sql;
EXECUTE polaris_habbicon_fk_stmt;
DEALLOCATE PREPARE polaris_habbicon_fk_stmt;

SET @polaris_habbicon_fk_sql := IF(
    EXISTS (
        SELECT 1
        FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = 'habbicons'
          AND CONSTRAINT_NAME = 'fk_habbicons_collection'
    ),
    'DO 0',
    'ALTER TABLE `habbicons` ADD CONSTRAINT `fk_habbicons_collection` FOREIGN KEY (`collection_id`) REFERENCES `habbicon_collections` (`id`)'
);
PREPARE polaris_habbicon_fk_stmt FROM @polaris_habbicon_fk_sql;
EXECUTE polaris_habbicon_fk_stmt;
DEALLOCATE PREPARE polaris_habbicon_fk_stmt;

SET @polaris_user_habbicon_fk := (
    SELECT CONSTRAINT_NAME
    FROM information_schema.REFERENTIAL_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_habbicons'
      AND REFERENCED_TABLE_NAME = 'habbicons'
    LIMIT 1
);
SET @polaris_user_habbicon_fk_sql := IF(
    @polaris_user_habbicon_fk IS NULL OR @polaris_user_habbicon_fk = 'fk_users_habbicons_habbicon',
    'DO 0',
    CONCAT('ALTER TABLE `users_habbicons` DROP FOREIGN KEY `', REPLACE(@polaris_user_habbicon_fk, '`', '``'), '`')
);
PREPARE polaris_user_habbicon_fk_stmt FROM @polaris_user_habbicon_fk_sql;
EXECUTE polaris_user_habbicon_fk_stmt;
DEALLOCATE PREPARE polaris_user_habbicon_fk_stmt;

SET @polaris_user_habbicon_fk_sql := IF(
    EXISTS (
        SELECT 1
        FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = 'users_habbicons'
          AND CONSTRAINT_NAME = 'fk_users_habbicons_habbicon'
    ),
    'DO 0',
    'ALTER TABLE `users_habbicons` ADD CONSTRAINT `fk_users_habbicons_habbicon` FOREIGN KEY (`habbicon_id`) REFERENCES `habbicons` (`id`)'
);
PREPARE polaris_user_habbicon_fk_stmt FROM @polaris_user_habbicon_fk_sql;
EXECUTE polaris_user_habbicon_fk_stmt;
DEALLOCATE PREPARE polaris_user_habbicon_fk_stmt;
