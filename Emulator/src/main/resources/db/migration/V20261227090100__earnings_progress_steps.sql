-- The achievement and level rows of the earnings window pay every step the player did not claim yet, not just the
-- newest one. This limits how many are paid in one claim: 0 = all, 1 = only the newest (as it was before).
INSERT IGNORE INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
('earnings.achievements.steps.max', '0', 'Most achievement score steps paid in one earnings claim, newest first; older ones are lost (0 = all, 1 = only the newest).'),
('earnings.level_progress.steps.max', '0', 'Most talent levels paid in one earnings claim, newest first; older ones are lost (0 = all, 1 = only the newest).');
