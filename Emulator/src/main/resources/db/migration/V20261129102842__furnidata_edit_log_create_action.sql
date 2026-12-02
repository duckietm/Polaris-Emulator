-- The furni editor logs 'create' when a save adds a new furnidata entry, but
-- furnidata_edit_log.action only allowed ('edit','revert'), so every such audit row
-- failed with "Data truncated for column 'action'". Append 'create' to the enum.
--
-- Appending a value at the end of an ENUM is an in-place, metadata-only change on
-- MariaDB; the table is a small audit log. State-aware: only the known old shape is
-- changed. Any other shape (already widened, free text, absent, or hand-altered) is
-- left alone so the hotel still boots; an unexpected one is reported in the
-- migration output, and only the editor's 'create' audit rows are affected.
SET @def := (SELECT COLUMN_TYPE FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA = DATABASE()
               AND TABLE_NAME = 'furnidata_edit_log'
               AND COLUMN_NAME = 'action');
SET @ddl := CASE
    WHEN @def = 'enum(''edit'',''revert'')'
        THEN 'ALTER TABLE `furnidata_edit_log` MODIFY `action` enum(''edit'',''revert'',''create'') NOT NULL DEFAULT ''edit'''
    WHEN @def IS NULL
        OR @def LIKE 'varchar(%'
        OR (@def LIKE 'enum(%' AND @def LIKE '%''edit''%' AND @def LIKE '%''revert''%' AND @def LIKE '%''create''%')
        THEN 'DO 0'
    ELSE 'SELECT ''furnidata_edit_log.action has an unexpected type and was left unchanged; furni editor create audit rows may fail'' AS polaris_migration_warning'
END;
PREPARE s FROM @ddl;
EXECUTE s;
DEALLOCATE PREPARE s;
