-- Texts of the floor plan editor's own refusals, which were fixed English lines in the server.
INSERT INTO `emulator_texts` (`key`, `value`) VALUES
    ('floorplan.save.cooldown', 'Please wait a few seconds before saving again.'),
    ('floorplan.pickup.too_many', 'Too many items would be picked up (%count% > %max%). Remove some furniture manually and save again.')
ON DUPLICATE KEY UPDATE `value` = `value`;

-- The official editor's rule: 1 refuses a plan with more than one tile in its first row and first column together
-- (the tile of the door). Off by default, so every plan that could be saved still can.
INSERT IGNORE INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.room.floorplan.single_edge_tile', '0', 'Floor plan editor: allow only one tile (the door) in the first row and first column together, as the official editor does.');
