-- The alert a player gets when a marketplace purchase is refused because the marketplace is off
-- (User.MARKETPLACE_DISABLED_BUY_TEXT). Idempotent: a hotel's own wording is kept.

INSERT INTO `emulator_texts` (`key`, `value`) VALUES
    ('hotel.marketplace.buy_disabled', 'The marketplace is closed right now. Please try again later.')
ON DUPLICATE KEY UPDATE `value` = `value`;
