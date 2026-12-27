-- What happened to a player's storage chests while they were away. The hotel keeps the last few per owner and deletes
-- them once they are told at the next login. No foreign keys: the chest and the room may be gone by then.
CREATE TABLE IF NOT EXISTS `wired_chest_notifications` (
    `id` INT(11) NOT NULL AUTO_INCREMENT,
    `owner_id` INT(11) NOT NULL,
    `chest_id` INT(11) NOT NULL,
    `room_id` INT(11) NOT NULL DEFAULT 0,
    `reason` TINYINT(4) NOT NULL DEFAULT 0,
    `chest_name` VARCHAR(64) NOT NULL DEFAULT '',
    `actor_name` VARCHAR(64) NOT NULL DEFAULT '',
    `amount` INT(11) NOT NULL DEFAULT 0,
    `created_at` INT(11) NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_wired_chest_notifications_owner` (`owner_id`, `id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci;
