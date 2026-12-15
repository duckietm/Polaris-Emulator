-- The alert a trade-locked player gets when a marketplace purchase is refused
-- (User.TRADE_LOCK_MARKETPLACE_BUY_TEXT). Idempotent: a hotel's own wording is kept.

INSERT INTO `emulator_texts` (`key`, `value`) VALUES
    ('hotel.trade_lock.marketplace_buy_blocked', 'Your account is trade locked, so you cannot buy from the marketplace right now.')
ON DUPLICATE KEY UPDATE `value` = `value`;
