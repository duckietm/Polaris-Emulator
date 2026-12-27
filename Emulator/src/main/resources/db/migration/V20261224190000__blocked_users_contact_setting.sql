-- Switch for refusing trades, gifts and mentions from a player the receiver blocked. Off keeps what the emulator did; a
-- value an operator already set is kept.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.blocked.users.refuse.contact.enabled', '0', 'Users: a blocked player cannot trade with, send gifts to or mention the player who blocked them.')
ON DUPLICATE KEY UPDATE `value` = `value`;
