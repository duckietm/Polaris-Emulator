-- :update_soundboard reads the soundboard clip folder: every new clip gets a clean file name, an entry in the asset
-- manifest (SoundData.json) and a pad in the catalog, then the open rooms get the new catalog. It writes files and
-- catalog rows, so only the top rank has it by default; a hotel that already set the permission keeps its choice.

INSERT INTO `permission_definitions` (`permission_key`, `max_value`, `comment`, `rank_7`) VALUES
	('cmd_update_soundboard', 1, 'Allows :update_soundboard to add the new clips of the soundboard folder to the asset manifest and the soundboard catalog.', 1)
ON DUPLICATE KEY UPDATE `comment` = VALUES(`comment`);

-- Both paths are read by the emulator itself, so it must see the asset files; empty turns the command off.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
	('soundboard.sync.sounds.path', '', 'Soundboard: folder of the clips read by :update_soundboard (the nitro-assets sounds/soundboard folder); empty: the command is off.'),
	('soundboard.sync.manifest.path', '', 'Soundboard: the asset manifest :update_soundboard adds new clips to (nitro-assets gamedata/SoundData.json); the old file is kept as .bak.'),
	('soundboard.sync.category', '', 'Soundboard: manifest category of the clips :update_soundboard adds; empty: the first category of the manifest.'),
	('soundboard.sync.min_rank', '1', 'Soundboard: lowest rank that may play a pad added by :update_soundboard.'),
	('soundboard.sync.cooldown.seconds', '0', 'Soundboard: own cooldown of a pad added by :update_soundboard, 0 to 3600 seconds.')
ON DUPLICATE KEY UPDATE `value` = `value`;

INSERT INTO `emulator_texts` (`key`, `value`) VALUES
	('commands.keys.cmd_update_soundboard', 'update_soundboard;reload_soundboard'),
	('commands.description.cmd_update_soundboard', ':update_soundboard - add the new clips of the soundboard folder as pads'),
	('commands.success.cmd_update_soundboard', 'Soundboard updated: %added% new pads, %renamed% files renamed, %manifest% manifest entries added, %unchanged% unchanged.'),
	('commands.error.cmd_update_soundboard.not_configured', 'Set soundboard.sync.sounds.path and soundboard.sync.manifest.path in emulator_settings first.'),
	('commands.error.cmd_update_soundboard.failed', 'The soundboard folder could not be read: %error%'),
	('commands.error.cmd_update_soundboard.catalog_stopped', 'Some pads were not added: the catalog is full or the database refused them.')
ON DUPLICATE KEY UPDATE `value` = `value`;
