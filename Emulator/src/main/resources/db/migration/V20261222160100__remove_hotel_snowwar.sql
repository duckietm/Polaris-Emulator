-- SnowStorm (SnowWar) is played on the website now (octane-cms), so the hotel's own SnowWar game is gone: its tables,
-- settings, staff permissions, command texts and unused arena room models are removed. The achievements, the badges,
-- the SnowStorm avatar effects and the snowstorm furni interactions stay.

DROP TABLE IF EXISTS `snowwar_game_tokens`;
DROP TABLE IF EXISTS `snowwar_scores`;
DROP TABLE IF EXISTS `snowwar_token_offers`;
DROP TABLE IF EXISTS `snowwar_arenas`;

DELETE FROM `emulator_settings`
WHERE `key` LIKE 'gamecenter.snowwar.%'
   OR `key` IN ('gamecenter.games.free.daily', 'gamecenter.game.leave.block.seconds', 'images.gamecenter.snowwar');

DELETE FROM `emulator_texts` WHERE `key` LIKE 'commands.%.cmd_snowwar_save%';

DELETE FROM `permission_definitions`
WHERE `permission_key` IN ('acc_snowwar_edit', 'cmd_snowwar_save', 'acc_snowwar_arena_build');

-- An arena model a room still uses is left alone.
DELETE FROM `room_models`
WHERE `name` LIKE 'snowstorm\_arena\_%'
  AND `name` NOT IN (SELECT `model` FROM `rooms`);
