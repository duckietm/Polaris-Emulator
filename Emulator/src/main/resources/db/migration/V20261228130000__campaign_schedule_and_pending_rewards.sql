-- Rewards of quests, daily tasks and reward tracks that are earned but not handed out yet. A row is written together
-- with the completion or claim it belongs to and removed once the reward is given, so a crash in between pays it at
-- the next login. Normally empty.
CREATE TABLE IF NOT EXISTS `users_pending_rewards` (
    `operation_id` VARCHAR(96) NOT NULL,
    `user_id` INT NOT NULL,
    `reward_type` VARCHAR(32) NOT NULL,
    `reward_extra` VARCHAR(255) NOT NULL DEFAULT '',
    `reward_amount` INT NOT NULL DEFAULT 1,
    `attempts` INT NOT NULL DEFAULT 0,
    `created_at` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (`operation_id`),
    KEY `idx_users_pending_rewards_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- One schedule for everything of a campaign: quests join by their campaign_code (a seasonal calendar's `<code>_<day>`
-- too), reward tracks by the new column. Times are unix seconds, 0 = no date. A campaign without a row runs as before.
CREATE TABLE IF NOT EXISTS `campaign_schedule` (
    `code` VARCHAR(64) NOT NULL,
    `name` VARCHAR(100) NOT NULL DEFAULT '',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1,
    `starts_at` INT NOT NULL DEFAULT 0,
    `ends_at` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

ALTER TABLE `reward_tracks` ADD COLUMN IF NOT EXISTS `campaign_code` VARCHAR(64) NOT NULL DEFAULT '';

-- The window of a free claim (the new-feature claim card), unix seconds, 0 = no date.
ALTER TABLE `special_items_free_claims` ADD COLUMN IF NOT EXISTS `starts_at` INT NOT NULL DEFAULT 0;
ALTER TABLE `special_items_free_claims` ADD COLUMN IF NOT EXISTS `ends_at` INT NOT NULL DEFAULT 0;
