-- The official Wired UI furni and their boxes: the five window furni (notification, warning,
-- confirmation, keyboard, cutscene options), whose window wf_act_open_ui shows to players, and the
-- six boxes (input and closed triggers, is open / not open conditions, open and close actions).
--
-- Sprite IDs are the official furnidata ones. A hotel that already carries a row keeps it and only
-- has interaction_type realigned. The 0/1 flags are quoted for the enum('0','1') columns of
-- Arcturus-derived hotels. No catalogue offers: these are staff furni. A window furni keeps its
-- window in items.wired_data, as the boxes keep their settings, so no table is added.

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19102, 'WIRED Window: Notification', 'wf_ui_notification', 's', 1, 1, 0.65,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'wf_ui_notification', 1, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_ui_notification'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19103, 'WIRED Window: Warning', 'wf_ui_warning', 's', 1, 1, 0.65,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'wf_ui_warning', 1, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_ui_warning'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19099, 'WIRED Window: Confirmation', 'wf_ui_confirmation', 's', 1, 1, 0.65,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'wf_ui_confirmation', 1, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_ui_confirmation'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19101, 'WIRED Window: Keyboard', 'wf_ui_keyboard', 's', 1, 1, 0.65,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'wf_ui_keyboard', 1, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_ui_keyboard'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19100, 'WIRED Window: Cutscene Options', 'wf_ui_cutscene_options', 's', 1, 1, 0.65,
       '1', '0', '0', '0', '1', '1', '0', '0', '1', 'wf_ui_cutscene_options', 1, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_ui_cutscene_options'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19097, 'WIRED Trigger: Window Closed', 'wf_trg_ui_closed', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_trg_ui_closed', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_trg_ui_closed'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19098, 'WIRED Trigger: Window Input', 'wf_trg_ui_input', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_trg_ui_input', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_trg_ui_input'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19091, 'WIRED Condition: Window Is Open', 'wf_cnd_ui_is_open', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_cnd_ui_is_open', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_cnd_ui_is_open'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19092, 'WIRED Condition: Window Is Not Open', 'wf_cnd_ui_not_open', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_cnd_ui_not_open', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_cnd_ui_not_open'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19082, 'WIRED Effect: Open Window', 'wf_act_open_ui', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_open_ui', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_open_ui'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19077, 'WIRED Effect: Close Window', 'wf_act_close_ui', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_close_ui', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_close_ui'
);

UPDATE `items_base` SET `interaction_type` = 'wf_ui_notification'
    WHERE `item_name` = 'wf_ui_notification' AND `interaction_type` <> 'wf_ui_notification';

UPDATE `items_base` SET `interaction_type` = 'wf_ui_warning'
    WHERE `item_name` = 'wf_ui_warning' AND `interaction_type` <> 'wf_ui_warning';

UPDATE `items_base` SET `interaction_type` = 'wf_ui_confirmation'
    WHERE `item_name` = 'wf_ui_confirmation' AND `interaction_type` <> 'wf_ui_confirmation';

UPDATE `items_base` SET `interaction_type` = 'wf_ui_keyboard'
    WHERE `item_name` = 'wf_ui_keyboard' AND `interaction_type` <> 'wf_ui_keyboard';

UPDATE `items_base` SET `interaction_type` = 'wf_ui_cutscene_options'
    WHERE `item_name` = 'wf_ui_cutscene_options' AND `interaction_type` <> 'wf_ui_cutscene_options';

UPDATE `items_base` SET `interaction_type` = 'wf_trg_ui_closed'
    WHERE `item_name` = 'wf_trg_ui_closed' AND `interaction_type` <> 'wf_trg_ui_closed';

UPDATE `items_base` SET `interaction_type` = 'wf_trg_ui_input'
    WHERE `item_name` = 'wf_trg_ui_input' AND `interaction_type` <> 'wf_trg_ui_input';

UPDATE `items_base` SET `interaction_type` = 'wf_cnd_ui_is_open'
    WHERE `item_name` = 'wf_cnd_ui_is_open' AND `interaction_type` <> 'wf_cnd_ui_is_open';

UPDATE `items_base` SET `interaction_type` = 'wf_cnd_ui_not_open'
    WHERE `item_name` = 'wf_cnd_ui_not_open' AND `interaction_type` <> 'wf_cnd_ui_not_open';

UPDATE `items_base` SET `interaction_type` = 'wf_act_open_ui'
    WHERE `item_name` = 'wf_act_open_ui' AND `interaction_type` <> 'wf_act_open_ui';

UPDATE `items_base` SET `interaction_type` = 'wf_act_close_ui'
    WHERE `item_name` = 'wf_act_close_ui' AND `interaction_type` <> 'wf_act_close_ui';
