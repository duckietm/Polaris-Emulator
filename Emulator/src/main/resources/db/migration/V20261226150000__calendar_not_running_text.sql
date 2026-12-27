-- The answer to :calendar while the campaign has not started yet or is over.
--
-- ON DUPLICATE KEY UPDATE value=value keeps a text a hotel already reworded.
INSERT INTO `emulator_texts` (`key`, `value`) VALUES
	('commands.error.cmd_calendar.not_running', 'That calendar campaign is not running at the moment.')
ON DUPLICATE KEY UPDATE `value` = `value`;
