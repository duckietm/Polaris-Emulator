-- The official client opens the Habbo Way once a player closes a moderator's warning. Off: a warning stays a message.
INSERT IGNORE INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
('modtools.caution.opens_habbo_way', '0', 'Opens the Habbo Way for a player who closes a warning from the moderators (1 = yes, 0 = no).');
