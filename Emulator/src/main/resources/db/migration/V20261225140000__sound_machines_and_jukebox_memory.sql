-- The nine sound machines play a playlist of song discs like the jukebox. An interaction an operator chose is kept.
UPDATE `items_base`
SET `interaction_type` = 'jukebox'
WHERE `interaction_type` = 'default'
  AND `item_name` IN ('sound_machine', 'sound_machine*1', 'sound_machine*2', 'sound_machine*3', 'sound_machine*4',
                      'sound_machine*5', 'sound_machine*6', 'sound_machine*7', 'sound_machine_pro');

-- The disc a jukebox played when its room unloaded and how far it was, so it goes on there when the room loads again.
ALTER TABLE `room_trax`
    ADD COLUMN IF NOT EXISTS `playing_item_id` INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS `playing_position_ms` INT NOT NULL DEFAULT 0;

-- Off: everyone with rights can add and remove discs. A value an operator already set is kept.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.jukebox.owner.only.enabled', '0', 'Jukebox: only the owner of the jukebox can add discs to and remove discs from its playlist.')
ON DUPLICATE KEY UPDATE `value` = `value`;
