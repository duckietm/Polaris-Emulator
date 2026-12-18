-- Sets the interaction type of the 38 new official wired furni (Wired UI, the simple boxes, the context menu and
-- the cinematic camera set) to the one the emulator runs them with: for each of them that is its classname.
--
-- The migrations V20261218120000 to V20261218150000 already do this for the rows they find. Run this again after
-- adding or re-importing these furni with a tool that gives them another interaction type (for example "default").
-- It only touches rows whose interaction type is wrong, so it is safe to run more than once. Restart the emulator,
-- or reload the items (:update_items), afterwards.

UPDATE `items_base`
SET `interaction_type` = `item_name`
WHERE `item_name` IN (
        -- Wired UI
        'wf_ui_notification',
        'wf_ui_warning',
        'wf_ui_confirmation',
        'wf_ui_keyboard',
        'wf_ui_cutscene_options',
        'wf_trg_ui_closed',
        'wf_trg_ui_input',
        'wf_cnd_ui_is_open',
        'wf_cnd_ui_not_open',
        'wf_act_open_ui',
        'wf_act_close_ui',
        -- Simple boxes
        'wf_act_give_user_effect',
        'wf_act_give_user_effect_sandbox',
        'wf_cnd_user_has_effect',
        'wf_cnd_not_user_has_effect',
        'wf_act_invite_group',
        'wf_act_remove_group',
        'wf_trg_group_membership',
        'wf_act_user_walk_to_furni',
        'wf_act_pet_move',
        'wf_act_play_trax_sound',
        'wf_act_set_speech_visibility',
        'wf_act_move_furni_towards',
        -- Context menu
        'wf_trg_click_context_menu',
        'wf_xtra_context_menu_item',
        -- Cinematic camera
        'wf_act_cine_control_camera',
        'wf_act_cine_stop_camera',
        'wf_act_cine_camera_shake',
        'wf_act_cine_move_camera',
        'wf_act_cine_follow_object',
        'wf_act_cine_zoom_camera',
        'wf_act_cine_camera_fx',
        'wf_act_cine_darkness',
        'wf_act_cine_speech',
        'wf_act_cine_close_speech',
        'wf_cnd_cine_camera_controlled',
        'wf_cnd_cine_no_camera_control',
        'wf_trg_cine_skip_camera'
    )
  AND `interaction_type` <> `item_name`;
