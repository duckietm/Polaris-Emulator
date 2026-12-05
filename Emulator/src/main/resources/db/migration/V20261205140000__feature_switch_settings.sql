-- Settings rows for switches that were read with a code default but never seeded, so operators can find them in
-- emulator_settings. Each row carries the default the code already used: nothing changes until an operator edits
-- it, and a value an operator already set is kept.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('inventory.furni_by_room.enabled', '0', 'Inventory: the Rooms tab lists the rooms that hold a player''s furni, with a pick up of all of it (client key inventory.furni_by_room.enabled too).'),
    ('users.name_change.paid.enabled', '0', 'Users: a player may buy a name change after the free one.'),
    ('users.name_change.paid.credits', '0', 'Users: price in credits of a paid name change (0 is free).'),
    ('users.name_change.paid.cooldown_days', '30', 'Users: days that must pass between two paid name changes.'),
    ('pets.retirement.enabled', '0', 'Pets: an owner may retire a pet from the inventory.'),
    ('pets.retirement.credits', '0', 'Pets: price in credits of retiring a pet (0 is free).'),
    ('hotel.catalog.clothing.unlock_on_purchase', '0', 'Catalogue: bought clothing unlocks in the avatar editor straight away.'),
    ('hotel.users.clothingvalidation.soldsets', '1', 'Users: a saved look may only wear sold clothing the player owns.')
ON DUPLICATE KEY UPDATE `value` = `value`;
