-- Three switches, all off: off keeps what the emulator did, and a value an operator already set is kept.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.lovelock.owner.required.enabled', '0', 'Love lock: the owner of the lock has to be one of the two players.'),
    ('hotel.pets.commands.owner.only.enabled', '0', 'Pets: only the owner can give a pet commands and open its training window.'),
    ('hotel.footballgate.keep.clothes.enabled', '0', 'Football gate: only the clothes in the gate''s outfit are replaced; without an outfit for the player''s gender nothing changes.')
ON DUPLICATE KEY UPDATE `value` = `value`;
