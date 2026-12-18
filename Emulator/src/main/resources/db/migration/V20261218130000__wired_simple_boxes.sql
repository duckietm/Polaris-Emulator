-- The official user effect, group, walk, pet, trax, speech visibility and move towards boxes: give user effect
-- (and its sandbox twin), user has / does not have effect, invite to / remove from group, group membership changed,
-- user walks to furni, pet walks to furni, play trax sound, set speech visibility and move furni towards.
--
-- Sprite IDs are the official furnidata ones. A hotel that already carries a row keeps it and only has
-- interaction_type realigned. The 0/1 flags are quoted for the enum('0','1') columns of Arcturus-derived hotels. No
-- catalogue offers: these are staff furni. The boxes keep their settings in items.wired_data.

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19078, 'WIRED Effect: Give User Effect', 'wf_act_give_user_effect', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_give_user_effect', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_give_user_effect'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19079, 'WIRED Effect: Give User Effect (Sandbox)', 'wf_act_give_user_effect_sandbox', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_give_user_effect_sandbox', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_give_user_effect_sandbox'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19093, 'WIRED Condition: User Has Effect', 'wf_cnd_user_has_effect', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_cnd_user_has_effect', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_cnd_user_has_effect'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19090, 'WIRED Condition: User Does Not Have Effect', 'wf_cnd_not_user_has_effect', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_cnd_not_user_has_effect', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_cnd_not_user_has_effect'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19080, 'WIRED Effect: Invite to Group', 'wf_act_invite_group', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_invite_group', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_invite_group'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19085, 'WIRED Effect: Remove from Group', 'wf_act_remove_group', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_remove_group', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_remove_group'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19096, 'WIRED Trigger: Group Membership Changed', 'wf_trg_group_membership', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_trg_group_membership', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_trg_group_membership'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19087, 'WIRED Effect: User Walks to Furni', 'wf_act_user_walk_to_furni', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_user_walk_to_furni', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_user_walk_to_furni'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19083, 'WIRED Effect: Pet Walks to Furni', 'wf_act_pet_move', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_pet_move', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_pet_move'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19084, 'WIRED Effect: Play Trax Sound', 'wf_act_play_trax_sound', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_play_trax_sound', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_play_trax_sound'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19086, 'WIRED Effect: Set Speech Visibility', 'wf_act_set_speech_visibility', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_set_speech_visibility', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_set_speech_visibility'
);

INSERT INTO `items_base`
    (`sprite_id`, `public_name`, `item_name`, `type`, `width`, `length`, `stack_height`,
     `allow_stack`, `allow_sit`, `allow_lay`, `allow_walk`, `allow_gift`, `allow_trade`,
     `allow_recycle`, `allow_marketplace_sell`, `allow_inventory_stack`, `interaction_type`,
     `interaction_modes_count`, `vending_ids`, `multiheight`, `customparams`)
SELECT 19081, 'WIRED Effect: Move Furni Towards a Target', 'wf_act_move_furni_towards', 's', 1, 1, 0.65,
       '1', '0', '0', '1', '1', '1', '0', '0', '1', 'wf_act_move_furni_towards', 2, '0', '', ''
WHERE NOT EXISTS (
    SELECT 1 FROM `items_base` WHERE `item_name` = 'wf_act_move_furni_towards'
);

UPDATE `items_base` SET `interaction_type` = 'wf_act_give_user_effect'
    WHERE `item_name` = 'wf_act_give_user_effect' AND `interaction_type` <> 'wf_act_give_user_effect';

UPDATE `items_base` SET `interaction_type` = 'wf_act_give_user_effect_sandbox'
    WHERE `item_name` = 'wf_act_give_user_effect_sandbox' AND `interaction_type` <> 'wf_act_give_user_effect_sandbox';

UPDATE `items_base` SET `interaction_type` = 'wf_cnd_user_has_effect'
    WHERE `item_name` = 'wf_cnd_user_has_effect' AND `interaction_type` <> 'wf_cnd_user_has_effect';

UPDATE `items_base` SET `interaction_type` = 'wf_cnd_not_user_has_effect'
    WHERE `item_name` = 'wf_cnd_not_user_has_effect' AND `interaction_type` <> 'wf_cnd_not_user_has_effect';

UPDATE `items_base` SET `interaction_type` = 'wf_act_invite_group'
    WHERE `item_name` = 'wf_act_invite_group' AND `interaction_type` <> 'wf_act_invite_group';

UPDATE `items_base` SET `interaction_type` = 'wf_act_remove_group'
    WHERE `item_name` = 'wf_act_remove_group' AND `interaction_type` <> 'wf_act_remove_group';

UPDATE `items_base` SET `interaction_type` = 'wf_trg_group_membership'
    WHERE `item_name` = 'wf_trg_group_membership' AND `interaction_type` <> 'wf_trg_group_membership';

UPDATE `items_base` SET `interaction_type` = 'wf_act_user_walk_to_furni'
    WHERE `item_name` = 'wf_act_user_walk_to_furni' AND `interaction_type` <> 'wf_act_user_walk_to_furni';

UPDATE `items_base` SET `interaction_type` = 'wf_act_pet_move'
    WHERE `item_name` = 'wf_act_pet_move' AND `interaction_type` <> 'wf_act_pet_move';

UPDATE `items_base` SET `interaction_type` = 'wf_act_play_trax_sound'
    WHERE `item_name` = 'wf_act_play_trax_sound' AND `interaction_type` <> 'wf_act_play_trax_sound';

UPDATE `items_base` SET `interaction_type` = 'wf_act_set_speech_visibility'
    WHERE `item_name` = 'wf_act_set_speech_visibility' AND `interaction_type` <> 'wf_act_set_speech_visibility';

UPDATE `items_base` SET `interaction_type` = 'wf_act_move_furni_towards'
    WHERE `item_name` = 'wf_act_move_furni_towards' AND `interaction_type` <> 'wf_act_move_furni_towards';

-- The effect lists of the user effect boxes. Empty keeps them as they ship: the non-sandbox boxes offer the effects of
-- the room's FX furni, the sandbox box takes any effect id.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('wired.user_effect.allowed', '', 'Wired: comma list of the effect ids the give user effect box and the user has effect conditions offer besides the effects of the FX furni placed in the room.'),
    ('wired.user_effect.sandbox_blocked', '', 'Wired: comma list of the effect ids the give user effect (sandbox) box refuses.')
ON DUPLICATE KEY UPDATE `value` = `value`;
