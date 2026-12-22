-- When a reward track row was created (unix milliseconds). A track deleted and created again under the
-- same id gets a new value, so its premium pass is a new ledger purchase and not a replay of the old one.
-- Additive and idempotent; existing rows keep 0 and their old ledger ids.
ALTER TABLE `reward_tracks` ADD COLUMN IF NOT EXISTS `created_ms` BIGINT NOT NULL DEFAULT 0;
