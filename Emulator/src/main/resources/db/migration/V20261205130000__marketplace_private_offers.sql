-- Private marketplace offers: a seller can put an item on sale for one player alone. recipient_id is that
-- player (0 for an ordinary, public offer); a private offer never shows in the marketplace search or its price
-- statistics, and only its recipient may buy it. Additive and guarded: rerunning it is a no-op. The feature is
-- off until an operator sets hotel.marketplace.private.enabled to 1.
ALTER TABLE `marketplace_items` ADD COLUMN IF NOT EXISTS `recipient_id` int(11) NOT NULL DEFAULT 0;
ALTER TABLE `marketplace_items` ADD INDEX IF NOT EXISTS `idx_marketplace_items_recipient` (`recipient_id`, `state`);

INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.marketplace.private.enabled', '0', 'Marketplace: sellers may offer an item to one player alone (a private offer).'),
    ('hotel.marketplace.private.friends_only', '1', 'Marketplace: a private offer can only be made to a friend of the seller.')
ON DUPLICATE KEY UPDATE `value` = `value`;
