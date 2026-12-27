-- What a hotel decides about storage chests. Only withdraw_owner_only is on: a chest that does not answer wired has no
-- lock its owner could close. The two prices are the ones chests always had.
INSERT IGNORE INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
('wired.chests.own_chests_only', '0', 'Initiate Transaction uses only chests of the owner of the box (1 = yes, 0 = any unlocked wired chest it picks).'),
('wired.chests.withdraw_owner_only', '1', 'Only the owner takes something out of a chest that is not a wired chest (0 = also everyone who may change the wired of the room).'),
('wired.chests.owner_trade_lock', '0', 'Refuses contracts on chests whose owner has a trade lock (1 = yes).'),
('wired.chests.upgrade_cost_credits', '10', 'Credits one capacity upgrade of a chest costs. Set the same key in the client configuration.'),
('wired.chests.upgrade_cost_diamonds', '10', 'Diamonds one capacity upgrade of a chest costs. Set the same key in the client configuration.');
