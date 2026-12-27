-- Optional. Run once on the hotel database, then restart the emulator or use :update_items.
-- Safe to run again: only rows that still have the interaction 'default' are changed.

-- 1. Look first: these are the rows that will change.
SELECT `id`, `item_name`, `interaction_type`
FROM `items_base`
WHERE `interaction_type` = 'default'
  AND `item_name` IN (
    'xmas_c25_mistletoelovelock', 'rewardtrack_lovelock', 'hween_c23_lovelock',
    'winter_c24_lovelock', 'sculptures_c25_lovelock', 'lovelock_test',
    'fball_trophybrasil_gold', 'fball_trophybrasil_silver', 'fball_trophybrasil_bronze'
  );

-- 2. Newer love locks: two players can lock and engrave them.
UPDATE `items_base`
SET `interaction_type` = 'love_lock'
WHERE `interaction_type` = 'default'
  AND `item_name` IN (
    'xmas_c25_mistletoelovelock', 'rewardtrack_lovelock', 'hween_c23_lovelock',
    'winter_c24_lovelock', 'sculptures_c25_lovelock', 'lovelock_test'
  );

-- 3. The prizes of the mystery trophy: as trophies they carry the text the player typed.
UPDATE `items_base`
SET `interaction_type` = 'trophy'
WHERE `interaction_type` = 'default'
  AND `item_name` IN ('fball_trophybrasil_gold', 'fball_trophybrasil_silver', 'fball_trophybrasil_bronze');
