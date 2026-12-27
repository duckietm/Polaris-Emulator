-- Blocking a player now also keeps their trades, gifts and mentions away. Set the value to 0 to allow them again.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.blocked.users.refuse.contact.enabled', '1', 'Users: a blocked player cannot trade with, send gifts to or mention the player who blocked them.')
ON DUPLICATE KEY UPDATE `value` = '1';
