-- The furni editor logs 'create' when a save adds a new furnidata entry, but
-- furnidata_edit_log.action only allowed ('edit','revert'), so every such audit row
-- failed with "Data truncated for column 'action'". Append 'create' to the enum.
--
-- Appending a value at the end of an ENUM is an in-place, metadata-only change on
-- MariaDB; the table is a small audit log. State-aware: the known old shape is
-- upgraded, a shape that already accepts 'create' is a no-op, anything else
-- stops for a manual look.
SET @def := (SELECT COLUMN_TYPE FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA = DATABASE()
               AND TABLE_NAME = 'furnidata_edit_log'
               AND COLUMN_NAME = 'action');
-- No-op when the column already accepts 'create' (any order), is free text, or is absent.
SET @ddl := CASE
    WHEN @def = 'enum(''edit'',''revert'')'
        THEN 'ALTER TABLE `furnidata_edit_log` MODIFY `action` enum(''edit'',''revert'',''create'') NOT NULL DEFAULT ''edit'''
    WHEN @def LIKE 'enum(%''edit''%' AND @def LIKE '%''revert''%' AND @def LIKE '%''create''%'
        THEN 'DO 0'
    WHEN @def LIKE 'varchar(%' OR @def IS NULL
        THEN 'DO 0'
    ELSE 'SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''furnidata_edit_log.action has an unexpected type; migrate manually'''
END;
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;
