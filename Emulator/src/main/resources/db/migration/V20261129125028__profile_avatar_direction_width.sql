-- The avatar direction (0-7) was created as TINYINT(1), which the MariaDB driver reports as a boolean: a row
-- copied before it is mapped (DetachedRows) read every direction but 0 as 1. TINYINT(3), like the two offsets,
-- reads as a number. Only the display width changes, so the values and the default stay as they are: it is a
-- one-byte integer either way. Rerunning it is a no-op. MariaDB DDL is not rollback-safe: recovery is a forward fix.
ALTER TABLE users
MODIFY COLUMN `profile_avatar_direction` TINYINT(3) NOT NULL DEFAULT 2;
