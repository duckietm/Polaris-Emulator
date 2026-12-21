-- The camera disabler (conf_camera_disable): a room configuration switch like conf_dice_disable. While it is on,
-- nobody can take a photo in the room (AIR ConfigurationItemStates.cameraDisabled).
--
-- The sprite ID follows the other Polaris furni; the hotel's FurnitureData needs a roomitemtypes entry with this ID
-- and classname. A hotel that already carries a row keeps it and only has interaction_type realigned. The 0/1 flags
-- are quoted for the enum('0','1') columns of Arcturus-derived hotels. No catalogue offer: this is staff furni.
INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 2000029856, 'Camera Disabler', 'conf_camera_disable', 's', 1, 1, 1.00,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'conf_camera_disable', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'conf_camera_disable'
);

UPDATE `items_base` SET `interaction_type` = 'conf_camera_disable'
    WHERE `item_name` = 'conf_camera_disable' AND `interaction_type` <> 'conf_camera_disable';
