-- The WIRED sound volume of the sound settings (AIR wiredVolume): the volume trax samples played by
-- wf_act_play_trax_sound use. 100 until a player moves the slider.
ALTER TABLE `users_settings` ADD COLUMN IF NOT EXISTS `volume_wired` INT NOT NULL DEFAULT 100;
