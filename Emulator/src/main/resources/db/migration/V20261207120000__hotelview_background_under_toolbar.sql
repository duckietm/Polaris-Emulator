-- Hotel view: whether the background runs on behind the toolbar (1, as before) or the view ends on top of it (0).
-- Set in the scene editor. Additive and guarded: rerunning it is a no-op.
ALTER TABLE `hotelview_landing_settings`
ADD COLUMN IF NOT EXISTS `background_under_toolbar` TINYINT(1) NOT NULL DEFAULT 1 AFTER `hall_of_fame_currency_type`;
