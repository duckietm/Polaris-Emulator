-- The moderation tool has a permission per action (acc_modtool_*), which only greyed out buttons in the client. On, the
-- server refuses the action as well. Off: acc_supporttool alone opens every action, as before.
INSERT IGNORE INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
('modtools.permissions.per_action', '0', 'Moderation tool: 1 = every action needs its own acc_modtool_* permission next to acc_supporttool, 0 = acc_supporttool is enough.');
