-- Gives every pet type a list of training commands.
--
-- Only the dragons come with a full list, so the training window of the other pets is empty and they ignore every
-- command. This fills the list of each pet type that has none, or nothing but one command (46, "Breed").
-- A type that already has two or more commands is left alone, so running it again changes nothing.
-- Only commands that exist in pet_commands_data are used; their levels stay as they are there.
--
-- Run it once on the hotel database, then use :update_pet_data or restart the emulator.
-- To give a pet type your own list instead, delete its rows from pet_commands and add your own.
-- To fill every type but the dragons again (after an older version of this script), run this line first:
--   DELETE FROM `pet_commands` WHERE `pet_id` NOT IN (12, 37);

DROP TEMPORARY TABLE IF EXISTS `tmp_pet_types_to_fill`;
CREATE TEMPORARY TABLE `tmp_pet_types_to_fill` (`pet_id` INT NOT NULL PRIMARY KEY);

-- 13 has no pet and a monster plant (16) is not trained.
INSERT INTO `tmp_pet_types_to_fill` (`pet_id`)
SELECT DISTINCT a.`pet_type`
FROM `pet_actions` a
LEFT JOIN (
    SELECT `pet_id`, COUNT(DISTINCT `command_id`) AS `total` FROM `pet_commands` GROUP BY `pet_id`
) c ON c.`pet_id` = a.`pet_type`
WHERE COALESCE(c.`total`, 0) <= 1
  AND a.`pet_type` NOT IN (13, 16);

DROP TEMPORARY TABLE IF EXISTS `tmp_pet_commands_wanted`;
CREATE TEMPORARY TABLE `tmp_pet_commands_wanted` (
    `pet_id` INT NOT NULL,
    `command_id` INT NOT NULL,
    PRIMARY KEY (`pet_id`, `command_id`)
);

-- The types without a list of their own learn what a dog learns.
INSERT IGNORE INTO `tmp_pet_commands_wanted` (`pet_id`, `command_id`)
SELECT t.`pet_id`, d.`command_id`
FROM `tmp_pet_types_to_fill` t
JOIN `pet_commands_data` d
    ON d.`command_id` IN (0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 24, 25, 26, 43)
WHERE t.`pet_id` NOT IN (8, 11, 15, 17, 20, 21, 22, 28, 29, 30);

-- The types with a list of their own.
INSERT IGNORE INTO `tmp_pet_commands_wanted` (`pet_id`, `command_id`)
SELECT t.`pet_id`, d.`command_id`
FROM `tmp_pet_types_to_fill` t
JOIN `pet_commands_data` d
    -- Spider.
    ON ((t.`pet_id` IN (8) AND d.`command_id` IN (0, 2, 3, 5, 6, 7, 9, 10, 11, 13, 14, 15, 16, 17, 19, 20, 21, 22, 23, 24, 25, 26))
    -- Frog.
    OR (t.`pet_id` IN (11) AND d.`command_id` IN (0, 1, 2, 3, 4, 5, 6, 7, 9, 13, 15, 16, 17, 27, 28, 29, 30, 31))
    -- Horse.
    OR (t.`pet_id` IN (15) AND d.`command_id` IN (0, 2, 3, 6, 7, 10, 11, 12, 14, 15, 16, 24, 25, 26, 43, 44, 45))
    -- Bunny and love bunny.
    OR (t.`pet_id` IN (17, 20) AND d.`command_id` IN (0, 2, 3, 6, 7, 11, 13, 15, 16, 17))
    -- Pigeons.
    OR (t.`pet_id` IN (21, 22) AND d.`command_id` IN (0, 1, 2, 3, 5, 7, 9, 10, 11, 13, 15, 16, 32, 33, 34))
    -- Baby cat.
    OR (t.`pet_id` IN (28) AND d.`command_id` IN (0, 1, 2, 3, 4, 6, 7, 8, 11, 12, 13, 14, 15, 16, 17, 24, 25, 26, 43))
    -- Baby dog.
    OR (t.`pet_id` IN (29) AND d.`command_id` IN (0, 1, 2, 3, 4, 6, 7, 8, 11, 13, 14, 15, 16, 17, 24, 25, 26, 43))
    -- Baby pig.
    OR (t.`pet_id` IN (30) AND d.`command_id` IN (0, 1, 2, 3, 4, 6, 7, 8, 10, 11, 12, 13, 14, 15, 16, 17, 24, 25, 26, 43)));

-- The pets that can have a baby: breed.
INSERT IGNORE INTO `tmp_pet_commands_wanted` (`pet_id`, `command_id`)
SELECT t.`pet_id`, d.`command_id`
FROM `tmp_pet_types_to_fill` t
JOIN `pet_actions` a ON a.`pet_type` = t.`pet_id` AND a.`offspring_type` <> -1
JOIN `pet_commands_data` d ON d.`command_id` = 46;

INSERT INTO `pet_commands` (`pet_id`, `command_id`)
SELECT w.`pet_id`, w.`command_id`
FROM `tmp_pet_commands_wanted` w
WHERE NOT EXISTS (
    SELECT 1 FROM `pet_commands` c WHERE c.`pet_id` = w.`pet_id` AND c.`command_id` = w.`command_id`
)
ORDER BY w.`pet_id`, w.`command_id`;

DROP TEMPORARY TABLE `tmp_pet_commands_wanted`;
DROP TEMPORARY TABLE `tmp_pet_types_to_fill`;
