-- The Kick Wars switch (conf_kickwars_enable) and the pet movement disabler (conf_pet_movement_disable): room
-- configuration switches like conf_camera_disable. While Kick Wars is on everybody in the room may kick everybody
-- else (the owner and unkickable staff excepted); while the pet movement disabler is on pets do not wander on their
-- own.
--
-- The sprite IDs follow the other Polaris furni; the hotel's FurnitureData needs roomitemtypes entries with these IDs
-- and classnames. A hotel that already carries a row (many have conf_kickwars_enable with interaction 'default')
-- keeps it and only has interaction_type realigned. The 0/1 flags are quoted for the enum('0','1') columns of
-- Arcturus-derived hotels. No catalogue offers: these are staff furni.
INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 2000029857, 'Kick Wars Enabler', 'conf_kickwars_enable', 's', 1, 1, 2.00,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'conf_kickwars_enable', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'conf_kickwars_enable'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 2000029858, 'Pet Movement Disabler', 'conf_pet_movement_disable', 's', 1, 1, 2.00,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'conf_pet_movement_disable', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'conf_pet_movement_disable'
);

UPDATE `items_base` SET `interaction_type` = 'conf_kickwars_enable', `interaction_modes_count` = 2
    WHERE `item_name` = 'conf_kickwars_enable'
      AND (`interaction_type` <> 'conf_kickwars_enable' OR `interaction_modes_count` < 2);

UPDATE `items_base` SET `interaction_type` = 'conf_pet_movement_disable', `interaction_modes_count` = 2
    WHERE `item_name` = 'conf_pet_movement_disable'
      AND (`interaction_type` <> 'conf_pet_movement_disable' OR `interaction_modes_count` < 2);
