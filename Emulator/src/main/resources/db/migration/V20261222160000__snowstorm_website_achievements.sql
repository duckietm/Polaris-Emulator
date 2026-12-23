-- The achievements of SnowStorm, which is played on the website (octane-cms): matches played, matches won and
-- opponents put in the snow. The website counts them through the RCON command progressachievement (or, while the hotel
-- is down, users_achievements_queue); the hotel keeps the progress and gives the badges ACH_SnowStorm<kind><level>
-- and the duckets. Same rows as the website's docs/snowstorm-achievements/achievements.sql, which skips what is
-- already there, so running both changes nothing.

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT rows_to_add.* FROM (
    SELECT 'SnowStormPlayed' AS `name`, 'games' AS `category`, 1 AS `level`, 5 AS `reward_amount`, 0 AS `reward_type`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'SnowStormPlayed', 'games', 2, 10, 0, 5, 5
    UNION ALL SELECT 'SnowStormPlayed', 'games', 3, 15, 0, 10, 10
    UNION ALL SELECT 'SnowStormPlayed', 'games', 4, 20, 0, 15, 25
    UNION ALL SELECT 'SnowStormPlayed', 'games', 5, 25, 0, 20, 50
    UNION ALL SELECT 'SnowStormPlayed', 'games', 6, 30, 0, 25, 100
    UNION ALL SELECT 'SnowStormPlayed', 'games', 7, 35, 0, 30, 200
    UNION ALL SELECT 'SnowStormPlayed', 'games', 8, 40, 0, 35, 400
    UNION ALL SELECT 'SnowStormPlayed', 'games', 9, 45, 0, 40, 700
    UNION ALL SELECT 'SnowStormPlayed', 'games', 10, 50, 0, 45, 1000
) AS rows_to_add
WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormPlayed');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT rows_to_add.* FROM (
    SELECT 'SnowStormWinner' AS `name`, 'games' AS `category`, 1 AS `level`, 5 AS `reward_amount`, 0 AS `reward_type`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'SnowStormWinner', 'games', 2, 10, 0, 5, 3
    UNION ALL SELECT 'SnowStormWinner', 'games', 3, 15, 0, 10, 10
    UNION ALL SELECT 'SnowStormWinner', 'games', 4, 20, 0, 15, 20
    UNION ALL SELECT 'SnowStormWinner', 'games', 5, 25, 0, 20, 40
    UNION ALL SELECT 'SnowStormWinner', 'games', 6, 30, 0, 25, 75
    UNION ALL SELECT 'SnowStormWinner', 'games', 7, 35, 0, 30, 150
    UNION ALL SELECT 'SnowStormWinner', 'games', 8, 40, 0, 35, 300
    UNION ALL SELECT 'SnowStormWinner', 'games', 9, 45, 0, 40, 500
    UNION ALL SELECT 'SnowStormWinner', 'games', 10, 50, 0, 45, 750
) AS rows_to_add
WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormWinner');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT rows_to_add.* FROM (
    SELECT 'SnowStormKnockout' AS `name`, 'games' AS `category`, 1 AS `level`, 5 AS `reward_amount`, 0 AS `reward_type`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'SnowStormKnockout', 'games', 2, 10, 0, 5, 25
    UNION ALL SELECT 'SnowStormKnockout', 'games', 3, 15, 0, 10, 75
    UNION ALL SELECT 'SnowStormKnockout', 'games', 4, 20, 0, 15, 150
    UNION ALL SELECT 'SnowStormKnockout', 'games', 5, 25, 0, 20, 300
    UNION ALL SELECT 'SnowStormKnockout', 'games', 6, 30, 0, 25, 600
    UNION ALL SELECT 'SnowStormKnockout', 'games', 7, 35, 0, 30, 1200
    UNION ALL SELECT 'SnowStormKnockout', 'games', 8, 40, 0, 35, 2500
    UNION ALL SELECT 'SnowStormKnockout', 'games', 9, 45, 0, 40, 5000
    UNION ALL SELECT 'SnowStormKnockout', 'games', 10, 50, 0, 45, 10000
) AS rows_to_add
WHERE NOT EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'SnowStormKnockout');
