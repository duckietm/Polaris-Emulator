-- The official wired context menu: the context menu item add-on (a button of the room's WIRED menu for units or
-- furni) and the "user clicks in the context menu" trigger.
--
-- Sprite IDs are the official furnidata ones. A hotel that already carries a row keeps it and only has
-- interaction_type realigned. The 0/1 flags are quoted for the enum('0','1') columns of Arcturus-derived hotels. No
-- catalogue offers: these are staff furni. The boxes keep their settings in items.wired_data.

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19104, 'WIRED Add-on: Context Menu Item', 'wf_xtra_context_menu_item', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_xtra_context_menu_item', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_xtra_context_menu_item'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19095, 'WIRED Trigger: User Clicks in the Context Menu', 'wf_trg_click_context_menu', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_trg_click_context_menu', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_trg_click_context_menu'
);

UPDATE `items_base` SET `interaction_type` = 'wf_xtra_context_menu_item'
    WHERE `item_name` = 'wf_xtra_context_menu_item' AND `interaction_type` <> 'wf_xtra_context_menu_item';

UPDATE `items_base` SET `interaction_type` = 'wf_trg_click_context_menu'
    WHERE `item_name` = 'wf_trg_click_context_menu' AND `interaction_type` <> 'wf_trg_click_context_menu';
