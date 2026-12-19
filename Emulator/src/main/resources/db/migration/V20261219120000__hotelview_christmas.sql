-- Hotel view: the Christmas decoration (snow, lights) drawn over the landing view when on (1). Off (0) by default,
-- so nothing changes for existing hotels. Set in the scene editor. Additive and guarded: rerunning it is a no-op.
ALTER TABLE `hotelview_landing_settings`
ADD COLUMN IF NOT EXISTS `christmas_enabled` TINYINT(1) NOT NULL DEFAULT 0 AFTER `background_under_toolbar`;
