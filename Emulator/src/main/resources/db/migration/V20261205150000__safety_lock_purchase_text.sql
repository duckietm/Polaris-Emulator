-- The alert a player with the account safety lock on gets when a purchase is refused (User.SAFETY_LOCK_PURCHASE_TEXT).
-- Idempotent: a hotel's own wording is kept.

INSERT INTO `emulator_texts` (`key`, `value`) VALUES
    ('hotel.safety_lock.purchase_blocked', 'Your account has a safety lock. Unlock it before you buy anything.')
ON DUPLICATE KEY UPDATE `value` = `value`;
