-- Start and end dates for quests, unix seconds as in `reward_tracks`; 0 = no date, so existing quests do not change.
-- A quest is offered from starts_at until ends_at; one that is being followed at its end expires. A day of the
-- seasonal calendar is a campaign `<prefix>_<day>` with the day as sort_order and seasonal_seconds above 0.
ALTER TABLE `quests` ADD COLUMN IF NOT EXISTS `starts_at` INT NOT NULL DEFAULT 0;
ALTER TABLE `quests` ADD COLUMN IF NOT EXISTS `ends_at` INT NOT NULL DEFAULT 0;
