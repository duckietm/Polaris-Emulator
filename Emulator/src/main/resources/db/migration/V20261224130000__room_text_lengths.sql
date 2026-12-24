-- The room settings accept a name of 60 characters and a password of 30, as the official client. The columns held 50
-- and 20, so a longer password was cut and never matched at the door. Each column keeps its own character set and
-- collation, and a column a hotel already made longer is left alone.
SET @polaris_room_text_lengths := (
    SELECT GROUP_CONCAT(
        CONCAT(
            'MODIFY `', c.COLUMN_NAME, '` VARCHAR(', IF(c.COLUMN_NAME = 'name', 60, 30), ')',
            ' CHARACTER SET ', c.CHARACTER_SET_NAME, ' COLLATE ', c.COLLATION_NAME,
            IF(c.IS_NULLABLE = 'NO', ' NOT NULL', ' NULL'),
            IF(c.COLUMN_DEFAULT IS NULL, '', CONCAT(' DEFAULT ', c.COLUMN_DEFAULT)))
        ORDER BY c.ORDINAL_POSITION SEPARATOR ', ')
    FROM information_schema.COLUMNS c
    WHERE c.TABLE_SCHEMA = DATABASE()
      AND c.TABLE_NAME = 'rooms'
      AND c.DATA_TYPE = 'varchar'
      AND ((c.COLUMN_NAME = 'name' AND c.CHARACTER_MAXIMUM_LENGTH < 60)
        OR (c.COLUMN_NAME = 'password' AND c.CHARACTER_MAXIMUM_LENGTH < 30))
);
SET @polaris_room_text_lengths := IF(@polaris_room_text_lengths IS NULL, 'DO 0', CONCAT('ALTER TABLE `rooms` ', @polaris_room_text_lengths));
PREPARE polaris_room_text_stmt FROM @polaris_room_text_lengths;
EXECUTE polaris_room_text_stmt;
DEALLOCATE PREPARE polaris_room_text_stmt;
