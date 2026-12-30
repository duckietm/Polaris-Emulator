-- SnowStorm is played on the website (octane-cms), which reports to the official achievements from now on: matches won
-- (SnowStormWin_), snowballs that hit an opponent (SnowStormHit_) and hits in a match that was won (SnowStormThrow_).
-- Their badges are ACH_SnowStormWin_1 and so on, so the underscore belongs to the name. The three made for the website
-- before are archived: they count no more, and what was earned stays with its badge, points and duckets.
-- The matches a player already won wait in the queue for their next login, which gives the levels, badges and rewards
-- that go with them. Running this again changes nothing: the wins are only taken over while the old one still counts.

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT rows_to_add.* FROM (
    SELECT 'SnowStormWin_' AS `name`, 'games' AS `category`, 1 AS `level`, 5 AS `reward_amount`, 0 AS `reward_type`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'SnowStormWin_', 'games', 2, 10, 0, 5, 25
    UNION ALL SELECT 'SnowStormWin_', 'games', 3, 15, 0, 10, 100
    UNION ALL SELECT 'SnowStormWin_', 'games', 4, 20, 0, 15, 400
    UNION ALL SELECT 'SnowStormWin_', 'games', 5, 25, 0, 20, 1000
    UNION ALL SELECT 'SnowStormWin_', 'games', 6, 30, 0, 25, 2000
    UNION ALL SELECT 'SnowStormWin_', 'games', 7, 35, 0, 30, 4000
    UNION ALL SELECT 'SnowStormWin_', 'games', 8, 40, 0, 35, 6000
    UNION ALL SELECT 'SnowStormWin_', 'games', 9, 45, 0, 40, 8000
    UNION ALL SELECT 'SnowStormWin_', 'games', 10, 50, 0, 45, 10000
) AS rows_to_add
WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormWin_');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT rows_to_add.* FROM (
    SELECT 'SnowStormHit_' AS `name`, 'games' AS `category`, 1 AS `level`, 5 AS `reward_amount`, 0 AS `reward_type`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'SnowStormHit_', 'games', 2, 10, 0, 5, 50
    UNION ALL SELECT 'SnowStormHit_', 'games', 3, 15, 0, 10, 500
    UNION ALL SELECT 'SnowStormHit_', 'games', 4, 20, 0, 15, 5000
    UNION ALL SELECT 'SnowStormHit_', 'games', 5, 25, 0, 20, 15000
    UNION ALL SELECT 'SnowStormHit_', 'games', 6, 30, 0, 25, 30000
    UNION ALL SELECT 'SnowStormHit_', 'games', 7, 35, 0, 30, 60000
    UNION ALL SELECT 'SnowStormHit_', 'games', 8, 40, 0, 35, 100000
    UNION ALL SELECT 'SnowStormHit_', 'games', 9, 45, 0, 40, 150000
    UNION ALL SELECT 'SnowStormHit_', 'games', 10, 50, 0, 45, 200000
) AS rows_to_add
WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormHit_');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT rows_to_add.* FROM (
    SELECT 'SnowStormThrow_' AS `name`, 'games' AS `category`, 1 AS `level`, 5 AS `reward_amount`, 0 AS `reward_type`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'SnowStormThrow_', 'games', 2, 10, 0, 5, 50
    UNION ALL SELECT 'SnowStormThrow_', 'games', 3, 15, 0, 10, 500
    UNION ALL SELECT 'SnowStormThrow_', 'games', 4, 20, 0, 15, 5000
    UNION ALL SELECT 'SnowStormThrow_', 'games', 5, 25, 0, 20, 15000
    UNION ALL SELECT 'SnowStormThrow_', 'games', 6, 30, 0, 25, 30000
    UNION ALL SELECT 'SnowStormThrow_', 'games', 7, 35, 0, 30, 60000
    UNION ALL SELECT 'SnowStormThrow_', 'games', 8, 40, 0, 35, 100000
    UNION ALL SELECT 'SnowStormThrow_', 'games', 9, 45, 0, 40, 150000
    UNION ALL SELECT 'SnowStormThrow_', 'games', 10, 50, 0, 45, 200000
) AS rows_to_add
WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormThrow_');

INSERT INTO `users_achievements_queue` (`user_id`, `achievement_id`, `amount`)
SELECT won.`user_id`, official.`id`, LEAST(2147483647, SUM(won.`amount`))
FROM (
    SELECT `user_id`, `progress` AS `amount` FROM `users_achievements`
    WHERE `achievement_name` = 'SnowStormWinner' AND `progress` > 0
    UNION ALL
    SELECT queued.`user_id`, queued.`amount` FROM `users_achievements_queue` AS queued
    JOIN `achievements` AS old ON old.`id` = queued.`achievement_id`
    WHERE old.`name` = 'SnowStormWinner' AND queued.`amount` > 0
) AS won
JOIN `achievements` AS official ON official.`name` = 'SnowStormWin_' AND official.`level` = 1
WHERE EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormWinner' AND `state` = 1)
GROUP BY won.`user_id`, official.`id`
ON DUPLICATE KEY UPDATE `amount` = LEAST(2147483647, CAST(`users_achievements_queue`.`amount` AS SIGNED) + VALUES(`amount`));

DELETE queued FROM `users_achievements_queue` AS queued
JOIN `achievements` AS old ON old.`id` = queued.`achievement_id`
WHERE old.`name` IN ('SnowStormPlayed', 'SnowStormWinner', 'SnowStormKnockout');

UPDATE `achievements` SET `state` = 2
WHERE `name` IN ('SnowStormPlayed', 'SnowStormWinner', 'SnowStormKnockout') AND `state` = 1;
