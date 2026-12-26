-- Achievements the emulator already counts and no migration defined, so they never progressed on a stock hotel.
-- Their badges are ACH_<name><level>, and each has as many levels as badges exist.
--
-- Each is added only where the hotel does not define an achievement of that name at all, so a hotel's own levels
-- and rewards are never touched. Rewards follow the existing achievements: duckets (reward type 0) of 5 x level,
-- and points of 5 x (level - 1), at least 5. The official numbers are not known: change them freely. Idempotent.
--
-- GnomeRespectReceiver and LeprechaunRespectReceiver stay undefined: there is no badge and no text for them.

-- The rooms a user builds, and the time others spend in them.

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'room_builder', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'RoomDecoFurniTypeCount' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 10 AS `progress_needed`
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 2, 10, 5, 20
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 3, 15, 10, 30
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 4, 20, 15, 40
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 5, 25, 20, 50
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 6, 30, 25, 65
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 7, 35, 30, 80
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 8, 40, 35, 100
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 9, 45, 40, 120
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 10, 50, 45, 140
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 11, 55, 50, 165
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 12, 60, 55, 190
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 13, 65, 60, 220
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 14, 70, 65, 250
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 15, 75, 70, 285
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 16, 80, 75, 320
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 17, 85, 80, 360
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 18, 90, 85, 400
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 19, 95, 90, 450
    UNION ALL SELECT 'RoomDecoFurniTypeCount', 20, 100, 95, 500
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'RoomDecoFurniTypeCount');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'room_builder', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'snowBoardBuild' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 10 AS `progress_needed`
    UNION ALL SELECT 'snowBoardBuild', 2, 10, 5, 20
    UNION ALL SELECT 'snowBoardBuild', 3, 15, 10, 30
    UNION ALL SELECT 'snowBoardBuild', 4, 20, 15, 45
    UNION ALL SELECT 'snowBoardBuild', 5, 25, 20, 60
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'snowBoardBuild');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'room_builder', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'RoomDecoHosting' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 30 AS `progress_needed`
    UNION ALL SELECT 'RoomDecoHosting', 2, 10, 5, 60
    UNION ALL SELECT 'RoomDecoHosting', 3, 15, 10, 120
    UNION ALL SELECT 'RoomDecoHosting', 4, 20, 15, 240
    UNION ALL SELECT 'RoomDecoHosting', 5, 25, 20, 480
    UNION ALL SELECT 'RoomDecoHosting', 6, 30, 25, 800
    UNION ALL SELECT 'RoomDecoHosting', 7, 35, 30, 1200
    UNION ALL SELECT 'RoomDecoHosting', 8, 40, 35, 1800
    UNION ALL SELECT 'RoomDecoHosting', 9, 45, 40, 2600
    UNION ALL SELECT 'RoomDecoHosting', 10, 50, 45, 3600
    UNION ALL SELECT 'RoomDecoHosting', 11, 55, 50, 5000
    UNION ALL SELECT 'RoomDecoHosting', 12, 60, 55, 7000
    UNION ALL SELECT 'RoomDecoHosting', 13, 65, 60, 9500
    UNION ALL SELECT 'RoomDecoHosting', 14, 70, 65, 12500
    UNION ALL SELECT 'RoomDecoHosting', 15, 75, 70, 16000
    UNION ALL SELECT 'RoomDecoHosting', 16, 80, 75, 20000
    UNION ALL SELECT 'RoomDecoHosting', 17, 85, 80, 25000
    UNION ALL SELECT 'RoomDecoHosting', 18, 90, 85, 32000
    UNION ALL SELECT 'RoomDecoHosting', 19, 95, 90, 40000
    UNION ALL SELECT 'RoomDecoHosting', 20, 100, 95, 50000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'RoomDecoHosting');

-- The tag fields: tiles in the owner's room (A, RbBunnyTag) and minutes skated (C).

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'TagA' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 10 AS `progress_needed`
    UNION ALL SELECT 'TagA', 2, 10, 5, 20
    UNION ALL SELECT 'TagA', 3, 15, 10, 30
    UNION ALL SELECT 'TagA', 4, 20, 15, 45
    UNION ALL SELECT 'TagA', 5, 25, 20, 60
    UNION ALL SELECT 'TagA', 6, 30, 25, 80
    UNION ALL SELECT 'TagA', 7, 35, 30, 100
    UNION ALL SELECT 'TagA', 8, 40, 35, 125
    UNION ALL SELECT 'TagA', 9, 45, 40, 150
    UNION ALL SELECT 'TagA', 10, 50, 45, 170
    UNION ALL SELECT 'TagA', 11, 55, 50, 200
    UNION ALL SELECT 'TagA', 12, 60, 55, 230
    UNION ALL SELECT 'TagA', 13, 65, 60, 260
    UNION ALL SELECT 'TagA', 14, 70, 65, 300
    UNION ALL SELECT 'TagA', 15, 75, 70, 340
    UNION ALL SELECT 'TagA', 16, 80, 75, 380
    UNION ALL SELECT 'TagA', 17, 85, 80, 430
    UNION ALL SELECT 'TagA', 18, 90, 85, 480
    UNION ALL SELECT 'TagA', 19, 95, 90, 540
    UNION ALL SELECT 'TagA', 20, 100, 95, 600
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'TagA');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'TagC' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'TagC', 2, 10, 5, 15
    UNION ALL SELECT 'TagC', 3, 15, 10, 30
    UNION ALL SELECT 'TagC', 4, 20, 15, 60
    UNION ALL SELECT 'TagC', 5, 25, 20, 120
    UNION ALL SELECT 'TagC', 6, 30, 25, 200
    UNION ALL SELECT 'TagC', 7, 35, 30, 300
    UNION ALL SELECT 'TagC', 8, 40, 35, 450
    UNION ALL SELECT 'TagC', 9, 45, 40, 650
    UNION ALL SELECT 'TagC', 10, 50, 45, 900
    UNION ALL SELECT 'TagC', 11, 55, 50, 1200
    UNION ALL SELECT 'TagC', 12, 60, 55, 1600
    UNION ALL SELECT 'TagC', 13, 65, 60, 2100
    UNION ALL SELECT 'TagC', 14, 70, 65, 2700
    UNION ALL SELECT 'TagC', 15, 75, 70, 3400
    UNION ALL SELECT 'TagC', 16, 80, 75, 4200
    UNION ALL SELECT 'TagC', 17, 85, 80, 5200
    UNION ALL SELECT 'TagC', 18, 90, 85, 6400
    UNION ALL SELECT 'TagC', 19, 95, 90, 8000
    UNION ALL SELECT 'TagC', 20, 100, 95, 10000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'TagC');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'RbTagA' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 10 AS `progress_needed`
    UNION ALL SELECT 'RbTagA', 2, 10, 5, 20
    UNION ALL SELECT 'RbTagA', 3, 15, 10, 30
    UNION ALL SELECT 'RbTagA', 4, 20, 15, 45
    UNION ALL SELECT 'RbTagA', 5, 25, 20, 60
    UNION ALL SELECT 'RbTagA', 6, 30, 25, 80
    UNION ALL SELECT 'RbTagA', 7, 35, 30, 100
    UNION ALL SELECT 'RbTagA', 8, 40, 35, 125
    UNION ALL SELECT 'RbTagA', 9, 45, 40, 150
    UNION ALL SELECT 'RbTagA', 10, 50, 45, 170
    UNION ALL SELECT 'RbTagA', 11, 55, 50, 200
    UNION ALL SELECT 'RbTagA', 12, 60, 55, 230
    UNION ALL SELECT 'RbTagA', 13, 65, 60, 260
    UNION ALL SELECT 'RbTagA', 14, 70, 65, 300
    UNION ALL SELECT 'RbTagA', 15, 75, 70, 340
    UNION ALL SELECT 'RbTagA', 16, 80, 75, 380
    UNION ALL SELECT 'RbTagA', 17, 85, 80, 430
    UNION ALL SELECT 'RbTagA', 18, 90, 85, 480
    UNION ALL SELECT 'RbTagA', 19, 95, 90, 540
    UNION ALL SELECT 'RbTagA', 20, 100, 95, 600
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'RbTagA');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'RbTagC' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'RbTagC', 2, 10, 5, 15
    UNION ALL SELECT 'RbTagC', 3, 15, 10, 30
    UNION ALL SELECT 'RbTagC', 4, 20, 15, 60
    UNION ALL SELECT 'RbTagC', 5, 25, 20, 120
    UNION ALL SELECT 'RbTagC', 6, 30, 25, 200
    UNION ALL SELECT 'RbTagC', 7, 35, 30, 300
    UNION ALL SELECT 'RbTagC', 8, 40, 35, 450
    UNION ALL SELECT 'RbTagC', 9, 45, 40, 650
    UNION ALL SELECT 'RbTagC', 10, 50, 45, 900
    UNION ALL SELECT 'RbTagC', 11, 55, 50, 1200
    UNION ALL SELECT 'RbTagC', 12, 60, 55, 1600
    UNION ALL SELECT 'RbTagC', 13, 65, 60, 2100
    UNION ALL SELECT 'RbTagC', 14, 70, 65, 2700
    UNION ALL SELECT 'RbTagC', 15, 75, 70, 3400
    UNION ALL SELECT 'RbTagC', 16, 80, 75, 4200
    UNION ALL SELECT 'RbTagC', 17, 85, 80, 5200
    UNION ALL SELECT 'RbTagC', 18, 90, 85, 6400
    UNION ALL SELECT 'RbTagC', 19, 95, 90, 8000
    UNION ALL SELECT 'RbTagC', 20, 100, 95, 10000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'RbTagC');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'RbBunnyTag' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 10 AS `progress_needed`
    UNION ALL SELECT 'RbBunnyTag', 2, 10, 5, 20
    UNION ALL SELECT 'RbBunnyTag', 3, 15, 10, 30
    UNION ALL SELECT 'RbBunnyTag', 4, 20, 15, 45
    UNION ALL SELECT 'RbBunnyTag', 5, 25, 20, 60
    UNION ALL SELECT 'RbBunnyTag', 6, 30, 25, 80
    UNION ALL SELECT 'RbBunnyTag', 7, 35, 30, 100
    UNION ALL SELECT 'RbBunnyTag', 8, 40, 35, 125
    UNION ALL SELECT 'RbBunnyTag', 9, 45, 40, 150
    UNION ALL SELECT 'RbBunnyTag', 10, 50, 45, 170
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'RbBunnyTag');

-- Team games: rounds played, rounds won, and the points played in the owner's room.

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'GamePlayed' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'GamePlayed', 2, 10, 5, 5
    UNION ALL SELECT 'GamePlayed', 3, 15, 10, 10
    UNION ALL SELECT 'GamePlayed', 4, 20, 15, 25
    UNION ALL SELECT 'GamePlayed', 5, 25, 20, 50
    UNION ALL SELECT 'GamePlayed', 6, 30, 25, 100
    UNION ALL SELECT 'GamePlayed', 7, 35, 30, 200
    UNION ALL SELECT 'GamePlayed', 8, 40, 35, 400
    UNION ALL SELECT 'GamePlayed', 9, 45, 40, 700
    UNION ALL SELECT 'GamePlayed', 10, 50, 45, 1000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'GamePlayed');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'GamePlayerExperience' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'GamePlayerExperience', 2, 10, 5, 3
    UNION ALL SELECT 'GamePlayerExperience', 3, 15, 10, 6
    UNION ALL SELECT 'GamePlayerExperience', 4, 20, 15, 10
    UNION ALL SELECT 'GamePlayerExperience', 5, 25, 20, 15
    UNION ALL SELECT 'GamePlayerExperience', 6, 30, 25, 25
    UNION ALL SELECT 'GamePlayerExperience', 7, 35, 30, 40
    UNION ALL SELECT 'GamePlayerExperience', 8, 40, 35, 60
    UNION ALL SELECT 'GamePlayerExperience', 9, 45, 40, 85
    UNION ALL SELECT 'GamePlayerExperience', 10, 50, 45, 120
    UNION ALL SELECT 'GamePlayerExperience', 11, 55, 50, 160
    UNION ALL SELECT 'GamePlayerExperience', 12, 60, 55, 210
    UNION ALL SELECT 'GamePlayerExperience', 13, 65, 60, 270
    UNION ALL SELECT 'GamePlayerExperience', 14, 70, 65, 340
    UNION ALL SELECT 'GamePlayerExperience', 15, 75, 70, 420
    UNION ALL SELECT 'GamePlayerExperience', 16, 80, 75, 520
    UNION ALL SELECT 'GamePlayerExperience', 17, 85, 80, 640
    UNION ALL SELECT 'GamePlayerExperience', 18, 90, 85, 780
    UNION ALL SELECT 'GamePlayerExperience', 19, 95, 90, 940
    UNION ALL SELECT 'GamePlayerExperience', 20, 100, 95, 1200
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'GamePlayerExperience');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'games', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'GameAuthorExperience' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 50 AS `progress_needed`
    UNION ALL SELECT 'GameAuthorExperience', 2, 10, 5, 125
    UNION ALL SELECT 'GameAuthorExperience', 3, 15, 10, 250
    UNION ALL SELECT 'GameAuthorExperience', 4, 20, 15, 400
    UNION ALL SELECT 'GameAuthorExperience', 5, 25, 20, 650
    UNION ALL SELECT 'GameAuthorExperience', 6, 30, 25, 1000
    UNION ALL SELECT 'GameAuthorExperience', 7, 35, 30, 1600
    UNION ALL SELECT 'GameAuthorExperience', 8, 40, 35, 2500
    UNION ALL SELECT 'GameAuthorExperience', 9, 45, 40, 3800
    UNION ALL SELECT 'GameAuthorExperience', 10, 50, 45, 6000
    UNION ALL SELECT 'GameAuthorExperience', 11, 55, 50, 9000
    UNION ALL SELECT 'GameAuthorExperience', 12, 60, 55, 13000
    UNION ALL SELECT 'GameAuthorExperience', 13, 65, 60, 18000
    UNION ALL SELECT 'GameAuthorExperience', 14, 70, 65, 25000
    UNION ALL SELECT 'GameAuthorExperience', 15, 75, 70, 34000
    UNION ALL SELECT 'GameAuthorExperience', 16, 80, 75, 45000
    UNION ALL SELECT 'GameAuthorExperience', 17, 85, 80, 60000
    UNION ALL SELECT 'GameAuthorExperience', 18, 90, 85, 80000
    UNION ALL SELECT 'GameAuthorExperience', 19, 95, 90, 105000
    UNION ALL SELECT 'GameAuthorExperience', 20, 100, 95, 140000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'GameAuthorExperience');

-- Pets: jumps, food points (40 a bite, 75 a drink) and monster plants bred (the emulator counts 5 for each).

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'pets', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'HorseJumping' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'HorseJumping', 2, 10, 5, 50
    UNION ALL SELECT 'HorseJumping', 3, 15, 10, 250
    UNION ALL SELECT 'HorseJumping', 4, 20, 15, 1000
    UNION ALL SELECT 'HorseJumping', 5, 25, 20, 2500
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'HorseJumping');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'pets', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'HorseConsecutiveJumpsCount' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 10 AS `progress_needed`
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 2, 10, 5, 25
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 3, 15, 10, 50
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 4, 20, 15, 90
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 5, 25, 20, 150
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 6, 30, 25, 230
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 7, 35, 30, 330
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 8, 40, 35, 450
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 9, 45, 40, 600
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 10, 50, 45, 800
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 11, 55, 50, 1050
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 12, 60, 55, 1350
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 13, 65, 60, 1700
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 14, 70, 65, 2100
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 15, 75, 70, 2600
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 16, 80, 75, 3200
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 17, 85, 80, 3900
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 18, 90, 85, 4700
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 19, 95, 90, 5600
    UNION ALL SELECT 'HorseConsecutiveJumpsCount', 20, 100, 95, 7000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'HorseConsecutiveJumpsCount');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'pets', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'PetFeeding' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 100 AS `progress_needed`
    UNION ALL SELECT 'PetFeeding', 2, 10, 5, 250
    UNION ALL SELECT 'PetFeeding', 3, 15, 10, 400
    UNION ALL SELECT 'PetFeeding', 4, 20, 15, 600
    UNION ALL SELECT 'PetFeeding', 5, 25, 20, 800
    UNION ALL SELECT 'PetFeeding', 6, 30, 25, 1000
    UNION ALL SELECT 'PetFeeding', 7, 35, 30, 2000
    UNION ALL SELECT 'PetFeeding', 8, 40, 35, 4000
    UNION ALL SELECT 'PetFeeding', 9, 45, 40, 8000
    UNION ALL SELECT 'PetFeeding', 10, 50, 45, 10000
    UNION ALL SELECT 'PetFeeding', 11, 55, 50, 13000
    UNION ALL SELECT 'PetFeeding', 12, 60, 55, 17000
    UNION ALL SELECT 'PetFeeding', 13, 65, 60, 22000
    UNION ALL SELECT 'PetFeeding', 14, 70, 65, 28000
    UNION ALL SELECT 'PetFeeding', 15, 75, 70, 35000
    UNION ALL SELECT 'PetFeeding', 16, 80, 75, 43000
    UNION ALL SELECT 'PetFeeding', 17, 85, 80, 52000
    UNION ALL SELECT 'PetFeeding', 18, 90, 85, 62000
    UNION ALL SELECT 'PetFeeding', 19, 95, 90, 75000
    UNION ALL SELECT 'PetFeeding', 20, 100, 95, 90000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'PetFeeding');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'pets', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'LeprechaunFeeding' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 100 AS `progress_needed`
    UNION ALL SELECT 'LeprechaunFeeding', 2, 10, 5, 250
    UNION ALL SELECT 'LeprechaunFeeding', 3, 15, 10, 400
    UNION ALL SELECT 'LeprechaunFeeding', 4, 20, 15, 600
    UNION ALL SELECT 'LeprechaunFeeding', 5, 25, 20, 800
    UNION ALL SELECT 'LeprechaunFeeding', 6, 30, 25, 1000
    UNION ALL SELECT 'LeprechaunFeeding', 7, 35, 30, 2000
    UNION ALL SELECT 'LeprechaunFeeding', 8, 40, 35, 4000
    UNION ALL SELECT 'LeprechaunFeeding', 9, 45, 40, 8000
    UNION ALL SELECT 'LeprechaunFeeding', 10, 50, 45, 10000
    UNION ALL SELECT 'LeprechaunFeeding', 11, 55, 50, 13000
    UNION ALL SELECT 'LeprechaunFeeding', 12, 60, 55, 17000
    UNION ALL SELECT 'LeprechaunFeeding', 13, 65, 60, 22000
    UNION ALL SELECT 'LeprechaunFeeding', 14, 70, 65, 28000
    UNION ALL SELECT 'LeprechaunFeeding', 15, 75, 70, 35000
    UNION ALL SELECT 'LeprechaunFeeding', 16, 80, 75, 43000
    UNION ALL SELECT 'LeprechaunFeeding', 17, 85, 80, 52000
    UNION ALL SELECT 'LeprechaunFeeding', 18, 90, 85, 62000
    UNION ALL SELECT 'LeprechaunFeeding', 19, 95, 90, 75000
    UNION ALL SELECT 'LeprechaunFeeding', 20, 100, 95, 90000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'LeprechaunFeeding');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'pets', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'MonsterPlantBreeder' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'MonsterPlantBreeder', 2, 10, 5, 15
    UNION ALL SELECT 'MonsterPlantBreeder', 3, 15, 10, 30
    UNION ALL SELECT 'MonsterPlantBreeder', 4, 20, 15, 60
    UNION ALL SELECT 'MonsterPlantBreeder', 5, 25, 20, 100
    UNION ALL SELECT 'MonsterPlantBreeder', 6, 30, 25, 175
    UNION ALL SELECT 'MonsterPlantBreeder', 7, 35, 30, 300
    UNION ALL SELECT 'MonsterPlantBreeder', 8, 40, 35, 500
    UNION ALL SELECT 'MonsterPlantBreeder', 9, 45, 40, 800
    UNION ALL SELECT 'MonsterPlantBreeder', 10, 50, 45, 1250
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'MonsterPlantBreeder');

-- Days in a row, minutes of music, sticky notes, fireworks, costume hoppers and guardian votes.

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'identity', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'Login' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 2 AS `progress_needed`
    UNION ALL SELECT 'Login', 2, 10, 5, 5
    UNION ALL SELECT 'Login', 3, 15, 10, 8
    UNION ALL SELECT 'Login', 4, 20, 15, 11
    UNION ALL SELECT 'Login', 5, 25, 20, 15
    UNION ALL SELECT 'Login', 6, 30, 25, 20
    UNION ALL SELECT 'Login', 7, 35, 30, 28
    UNION ALL SELECT 'Login', 8, 40, 35, 35
    UNION ALL SELECT 'Login', 9, 45, 40, 42
    UNION ALL SELECT 'Login', 10, 50, 45, 50
    UNION ALL SELECT 'Login', 11, 55, 50, 60
    UNION ALL SELECT 'Login', 12, 60, 55, 75
    UNION ALL SELECT 'Login', 13, 65, 60, 90
    UNION ALL SELECT 'Login', 14, 70, 65, 110
    UNION ALL SELECT 'Login', 15, 75, 70, 130
    UNION ALL SELECT 'Login', 16, 80, 75, 155
    UNION ALL SELECT 'Login', 17, 85, 80, 180
    UNION ALL SELECT 'Login', 18, 90, 85, 220
    UNION ALL SELECT 'Login', 19, 95, 90, 280
    UNION ALL SELECT 'Login', 20, 100, 95, 365
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'Login');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'music', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'MusicPlayer' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 5 AS `progress_needed`
    UNION ALL SELECT 'MusicPlayer', 2, 10, 5, 15
    UNION ALL SELECT 'MusicPlayer', 3, 15, 10, 30
    UNION ALL SELECT 'MusicPlayer', 4, 20, 15, 60
    UNION ALL SELECT 'MusicPlayer', 5, 25, 20, 120
    UNION ALL SELECT 'MusicPlayer', 6, 30, 25, 200
    UNION ALL SELECT 'MusicPlayer', 7, 35, 30, 300
    UNION ALL SELECT 'MusicPlayer', 8, 40, 35, 450
    UNION ALL SELECT 'MusicPlayer', 9, 45, 40, 650
    UNION ALL SELECT 'MusicPlayer', 10, 50, 45, 900
    UNION ALL SELECT 'MusicPlayer', 11, 55, 50, 1200
    UNION ALL SELECT 'MusicPlayer', 12, 60, 55, 1600
    UNION ALL SELECT 'MusicPlayer', 13, 65, 60, 2100
    UNION ALL SELECT 'MusicPlayer', 14, 70, 65, 2700
    UNION ALL SELECT 'MusicPlayer', 15, 75, 70, 3400
    UNION ALL SELECT 'MusicPlayer', 16, 80, 75, 4200
    UNION ALL SELECT 'MusicPlayer', 17, 85, 80, 5200
    UNION ALL SELECT 'MusicPlayer', 18, 90, 85, 6400
    UNION ALL SELECT 'MusicPlayer', 19, 95, 90, 8000
    UNION ALL SELECT 'MusicPlayer', 20, 100, 95, 10000
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'MusicPlayer');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'social', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'NotesLeft' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'NotesLeft', 2, 10, 5, 3
    UNION ALL SELECT 'NotesLeft', 3, 15, 10, 6
    UNION ALL SELECT 'NotesLeft', 4, 20, 15, 10
    UNION ALL SELECT 'NotesLeft', 5, 25, 20, 15
    UNION ALL SELECT 'NotesLeft', 6, 30, 25, 25
    UNION ALL SELECT 'NotesLeft', 7, 35, 30, 40
    UNION ALL SELECT 'NotesLeft', 8, 40, 35, 60
    UNION ALL SELECT 'NotesLeft', 9, 45, 40, 85
    UNION ALL SELECT 'NotesLeft', 10, 50, 45, 120
    UNION ALL SELECT 'NotesLeft', 11, 55, 50, 160
    UNION ALL SELECT 'NotesLeft', 12, 60, 55, 210
    UNION ALL SELECT 'NotesLeft', 13, 65, 60, 270
    UNION ALL SELECT 'NotesLeft', 14, 70, 65, 340
    UNION ALL SELECT 'NotesLeft', 15, 75, 70, 420
    UNION ALL SELECT 'NotesLeft', 16, 80, 75, 520
    UNION ALL SELECT 'NotesLeft', 17, 85, 80, 640
    UNION ALL SELECT 'NotesLeft', 18, 90, 85, 780
    UNION ALL SELECT 'NotesLeft', 19, 95, 90, 940
    UNION ALL SELECT 'NotesLeft', 20, 100, 95, 1200
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'NotesLeft');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'social', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'NotesReceived' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'NotesReceived', 2, 10, 5, 3
    UNION ALL SELECT 'NotesReceived', 3, 15, 10, 6
    UNION ALL SELECT 'NotesReceived', 4, 20, 15, 10
    UNION ALL SELECT 'NotesReceived', 5, 25, 20, 15
    UNION ALL SELECT 'NotesReceived', 6, 30, 25, 25
    UNION ALL SELECT 'NotesReceived', 7, 35, 30, 40
    UNION ALL SELECT 'NotesReceived', 8, 40, 35, 60
    UNION ALL SELECT 'NotesReceived', 9, 45, 40, 85
    UNION ALL SELECT 'NotesReceived', 10, 50, 45, 120
    UNION ALL SELECT 'NotesReceived', 11, 55, 50, 160
    UNION ALL SELECT 'NotesReceived', 12, 60, 55, 210
    UNION ALL SELECT 'NotesReceived', 13, 65, 60, 270
    UNION ALL SELECT 'NotesReceived', 14, 70, 65, 340
    UNION ALL SELECT 'NotesReceived', 15, 75, 70, 420
    UNION ALL SELECT 'NotesReceived', 16, 80, 75, 520
    UNION ALL SELECT 'NotesReceived', 17, 85, 80, 640
    UNION ALL SELECT 'NotesReceived', 18, 90, 85, 780
    UNION ALL SELECT 'NotesReceived', 19, 95, 90, 940
    UNION ALL SELECT 'NotesReceived', 20, 100, 95, 1200
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'NotesReceived');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'explore', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'FireworksCharger' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'FireworksCharger', 2, 10, 5, 3
    UNION ALL SELECT 'FireworksCharger', 3, 15, 10, 6
    UNION ALL SELECT 'FireworksCharger', 4, 20, 15, 10
    UNION ALL SELECT 'FireworksCharger', 5, 25, 20, 15
    UNION ALL SELECT 'FireworksCharger', 6, 30, 25, 25
    UNION ALL SELECT 'FireworksCharger', 7, 35, 30, 40
    UNION ALL SELECT 'FireworksCharger', 8, 40, 35, 60
    UNION ALL SELECT 'FireworksCharger', 9, 45, 40, 85
    UNION ALL SELECT 'FireworksCharger', 10, 50, 45, 120
    UNION ALL SELECT 'FireworksCharger', 11, 55, 50, 160
    UNION ALL SELECT 'FireworksCharger', 12, 60, 55, 210
    UNION ALL SELECT 'FireworksCharger', 13, 65, 60, 270
    UNION ALL SELECT 'FireworksCharger', 14, 70, 65, 340
    UNION ALL SELECT 'FireworksCharger', 15, 75, 70, 420
    UNION ALL SELECT 'FireworksCharger', 16, 80, 75, 520
    UNION ALL SELECT 'FireworksCharger', 17, 85, 80, 640
    UNION ALL SELECT 'FireworksCharger', 18, 90, 85, 780
    UNION ALL SELECT 'FireworksCharger', 19, 95, 90, 940
    UNION ALL SELECT 'FireworksCharger', 20, 100, 95, 1200
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'FireworksCharger');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'explore', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'CostumeHopper' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 1 AS `progress_needed`
    UNION ALL SELECT 'CostumeHopper', 2, 10, 5, 10
    UNION ALL SELECT 'CostumeHopper', 3, 15, 10, 50
    UNION ALL SELECT 'CostumeHopper', 4, 20, 15, 200
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'CostumeHopper');

INSERT INTO `achievements` (`name`, `category`, `level`, `reward_amount`, `reward_type`, `points`, `progress_needed`)
SELECT seed.`name`, 'explore', seed.`level`, seed.`reward_amount`, 0, seed.`points`, seed.`progress_needed`
FROM (
    SELECT 'GuideChatReviewer' AS `name`, 1 AS `level`, 5 AS `reward_amount`, 5 AS `points`, 2 AS `progress_needed`
    UNION ALL SELECT 'GuideChatReviewer', 2, 10, 5, 5
    UNION ALL SELECT 'GuideChatReviewer', 3, 15, 10, 10
    UNION ALL SELECT 'GuideChatReviewer', 4, 20, 15, 15
    UNION ALL SELECT 'GuideChatReviewer', 5, 25, 20, 30
    UNION ALL SELECT 'GuideChatReviewer', 6, 30, 25, 55
    UNION ALL SELECT 'GuideChatReviewer', 7, 35, 30, 85
    UNION ALL SELECT 'GuideChatReviewer', 8, 40, 35, 115
    UNION ALL SELECT 'GuideChatReviewer', 9, 45, 40, 150
    UNION ALL SELECT 'GuideChatReviewer', 10, 50, 45, 200
) seed
WHERE NOT EXISTS (SELECT 1 FROM (SELECT `name` FROM `achievements`) present WHERE present.`name` = 'GuideChatReviewer');
