-- The official wired cinematic camera set: control / stop / shake / move / follow / zoom camera, camera fx,
-- darkness, cinematic speech and close speech effects, camera controlled / not controlled conditions and the skip
-- camera control trigger.
--
-- Sprite IDs are the official furnidata ones. A hotel that already carries a row keeps it and only has
-- interaction_type realigned. The 0/1 flags are quoted for the enum('0','1') columns of Arcturus-derived hotels. No
-- catalogue offers: these are staff furni. The boxes keep their settings in items.wired_data.

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19070, 'WIRED Effect: Control Camera', 'wf_act_cine_control_camera', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_control_camera', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_control_camera'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19075, 'WIRED Effect: Stop Camera', 'wf_act_cine_stop_camera', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_stop_camera', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_stop_camera'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19068, 'WIRED Effect: Camera Shake', 'wf_act_cine_camera_shake', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_camera_shake', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_camera_shake'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19073, 'WIRED Effect: Move Camera', 'wf_act_cine_move_camera', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_move_camera', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_move_camera'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19072, 'WIRED Effect: Camera Follows Object', 'wf_act_cine_follow_object', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_follow_object', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_follow_object'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19076, 'WIRED Effect: Zoom Camera', 'wf_act_cine_zoom_camera', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_zoom_camera', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_zoom_camera'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19067, 'WIRED Effect: Camera Effect', 'wf_act_cine_camera_fx', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_camera_fx', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_camera_fx'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19071, 'WIRED Effect: Darkness', 'wf_act_cine_darkness', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_darkness', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_darkness'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19074, 'WIRED Effect: Cinematic Speech', 'wf_act_cine_speech', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_speech', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_speech'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19069, 'WIRED Effect: Close Cinematic Speech', 'wf_act_cine_close_speech', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_cine_close_speech', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_cine_close_speech'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19088, 'WIRED Condition: Camera Is Controlled', 'wf_cnd_cine_camera_controlled', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_cnd_cine_camera_controlled', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_cnd_cine_camera_controlled'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19089, 'WIRED Condition: Camera Is Not Controlled', 'wf_cnd_cine_no_camera_control', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_cnd_cine_no_camera_control', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_cnd_cine_no_camera_control'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19094, 'WIRED Trigger: User Skips Camera Control', 'wf_trg_cine_skip_camera', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_trg_cine_skip_camera', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_trg_cine_skip_camera'
);

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_control_camera'
    WHERE `item_name` = 'wf_act_cine_control_camera' AND `interaction_type` <> 'wf_act_cine_control_camera';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_stop_camera'
    WHERE `item_name` = 'wf_act_cine_stop_camera' AND `interaction_type` <> 'wf_act_cine_stop_camera';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_camera_shake'
    WHERE `item_name` = 'wf_act_cine_camera_shake' AND `interaction_type` <> 'wf_act_cine_camera_shake';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_move_camera'
    WHERE `item_name` = 'wf_act_cine_move_camera' AND `interaction_type` <> 'wf_act_cine_move_camera';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_follow_object'
    WHERE `item_name` = 'wf_act_cine_follow_object' AND `interaction_type` <> 'wf_act_cine_follow_object';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_zoom_camera'
    WHERE `item_name` = 'wf_act_cine_zoom_camera' AND `interaction_type` <> 'wf_act_cine_zoom_camera';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_camera_fx'
    WHERE `item_name` = 'wf_act_cine_camera_fx' AND `interaction_type` <> 'wf_act_cine_camera_fx';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_darkness'
    WHERE `item_name` = 'wf_act_cine_darkness' AND `interaction_type` <> 'wf_act_cine_darkness';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_speech'
    WHERE `item_name` = 'wf_act_cine_speech' AND `interaction_type` <> 'wf_act_cine_speech';

UPDATE `items_base` SET `interaction_type` = 'wf_act_cine_close_speech'
    WHERE `item_name` = 'wf_act_cine_close_speech' AND `interaction_type` <> 'wf_act_cine_close_speech';

UPDATE `items_base` SET `interaction_type` = 'wf_cnd_cine_camera_controlled'
    WHERE `item_name` = 'wf_cnd_cine_camera_controlled' AND `interaction_type` <> 'wf_cnd_cine_camera_controlled';

UPDATE `items_base` SET `interaction_type` = 'wf_cnd_cine_no_camera_control'
    WHERE `item_name` = 'wf_cnd_cine_no_camera_control' AND `interaction_type` <> 'wf_cnd_cine_no_camera_control';

UPDATE `items_base` SET `interaction_type` = 'wf_trg_cine_skip_camera'
    WHERE `item_name` = 'wf_trg_cine_skip_camera' AND `interaction_type` <> 'wf_trg_cine_skip_camera';
