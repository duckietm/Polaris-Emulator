-- Door mode 7, "friends only": the room stays listed, but only the owner's friends (and whoever has rights,
-- and staff) get in. Room state is stored by name, so the enum gains 'friends_only'. Widening an enum keeps
-- every existing value valid, so rerunning it is a no-op. MariaDB DDL is not rollback-safe: recovery is a
-- forward fix.
ALTER TABLE rooms
MODIFY COLUMN `state` ENUM('open','locked','password','invisible','friends_only') NOT NULL DEFAULT 'open';
