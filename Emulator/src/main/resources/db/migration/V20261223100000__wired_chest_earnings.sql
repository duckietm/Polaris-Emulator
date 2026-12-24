-- Credits a contract pays into a full wired coin chest wait in the chest owner's earnings window, in Habbo's row
-- "Wired chests" (AIR earnings category 12), until the owner claims them.
INSERT IGNORE INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
('earnings.wired_chest.enabled', '1', 'Enable the wired chests earnings row (credits a full wired coin chest passes on to its owner).'),
('earnings.wired_chest.native.enabled', '1', 'The wired chests earnings row holds those credits (0 pays an online owner straight into the purse).');
