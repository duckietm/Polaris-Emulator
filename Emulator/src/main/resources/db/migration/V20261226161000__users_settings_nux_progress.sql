-- The new user tour's next step and the welcome gift, stored apart from `nux` (the tour is over): a player who left
-- during the tour lost the rest of it and the gift. No player is changed here: one with `nux` = '1' and `nux_step`
-- still 1 finished before these columns existed (or was marked so by a website) and counts as having had the gift.
ALTER TABLE `users_settings` ADD COLUMN IF NOT EXISTS `nux_step` INT NOT NULL DEFAULT 1;
ALTER TABLE `users_settings` ADD COLUMN IF NOT EXISTS `nux_reward` TINYINT(1) NOT NULL DEFAULT 0;
