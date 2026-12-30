-- Community goals: what else counts for a goal besides votes. Empty = nothing, 'credits' = every credit spent in the shop
-- adds one point for the player and the community. A goal with vote options only counts its votes.
ALTER TABLE `community_goals` ADD COLUMN IF NOT EXISTS `contribution_source` VARCHAR(32) NOT NULL DEFAULT '';

-- A vote gives its voter one point from now on. The votes a running goal already has are booked the same way; running
-- this again changes nothing.
INSERT IGNORE INTO `community_goal_contributions` (`goal_id`, `user_id`, `score`, `updated_at`)
SELECT v.`goal_id`, v.`user_id`, 1, v.`voted_at`
FROM `community_goal_votes` v
INNER JOIN `community_goals` g ON g.`id` = v.`goal_id`
WHERE g.`expires_at` = 0 OR g.`expires_at` > UNIX_TIMESTAMP();

UPDATE `community_goals` g
SET g.`total_score` = (SELECT COUNT(*) FROM `community_goal_votes` v WHERE v.`goal_id` = g.`id`)
WHERE g.`total_score` = 0
  AND (g.`expires_at` = 0 OR g.`expires_at` > UNIX_TIMESTAMP())
  AND EXISTS (SELECT 1 FROM `community_goal_votes` v WHERE v.`goal_id` = g.`id`);

-- Bonus rare. The website adds a row for credits a player bought with money; the hotel takes it over at the player's
-- next login or hotel view visit and removes it. Normally empty.
CREATE TABLE IF NOT EXISTS `users_credit_purchases` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` INT NOT NULL,
    `credits` INT NOT NULL,
    `source` VARCHAR(64) NOT NULL DEFAULT '',
    `created_at` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_users_credit_purchases_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- The bought credits a player has towards the next bonus rare, and how many they were given.
CREATE TABLE IF NOT EXISTS `users_bonus_rare` (
    `user_id` INT NOT NULL,
    `credits` INT NOT NULL DEFAULT 0,
    `rares_given` INT NOT NULL DEFAULT 0,
    `updated_at` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotelview.promotional.bought_credits.enabled', '0', 'Count bought credits for the bonus rare of the hotel view and give hotelview.promotional.reward.name for every hotelview.promotional.points of them. Off = the bar shows the balance of hotelview.promotional.points.type and nothing is given.')
ON DUPLICATE KEY UPDATE `value` = `value`;
