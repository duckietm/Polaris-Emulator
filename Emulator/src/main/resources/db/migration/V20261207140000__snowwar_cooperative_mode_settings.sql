-- SnowWar cooperative "Snowman defence" mode (players against server-played snow bandits). Off by default;
-- every row carries the default the code already uses, and a value an operator already set is kept.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('gamecenter.snowwar.pve.enabled', '0', 'SnowWar: the cooperative "Snowman defence" mode is on: the lobby leader may pick it instead of the team battle.'),
    ('gamecenter.snowwar.pve.players.min', '1', 'SnowWar: players needed before a cooperative match starts.'),
    ('gamecenter.snowwar.pve.players.max', '4', 'SnowWar: most players in one cooperative match.'),
    ('gamecenter.snowwar.pve.scores.enabled', '0', 'SnowWar: cooperative matches count for the SnowWar score lists.'),
    ('gamecenter.snowwar.pve.game.length.seconds', '300', 'SnowWar: longest a cooperative match lasts; the players win when the snowman still stands at the end.'),
    ('gamecenter.snowwar.pve.waves', '5', 'SnowWar: number of waves of snow bandits.'),
    ('gamecenter.snowwar.pve.wave.enemies.base', '2', 'SnowWar: snow bandits in the first wave.'),
    ('gamecenter.snowwar.pve.wave.enemies.step', '1', 'SnowWar: extra snow bandits each next wave.'),
    ('gamecenter.snowwar.pve.wave.enemies.per.player', '1', 'SnowWar: extra snow bandits per player beyond the first.'),
    ('gamecenter.snowwar.pve.wave.enemies.max', '10', 'SnowWar: most snow bandits in one wave.'),
    ('gamecenter.snowwar.pve.wave.delay.seconds', '5', 'SnowWar: pause between a cleared wave and the next one.'),
    ('gamecenter.snowwar.pve.snowman.hitpoints', '25', 'SnowWar: hits the snowman takes before it falls; restored at each new wave.'),
    ('gamecenter.snowwar.pve.bot.health', '2', 'SnowWar: hits that knock a snow bandit out.'),
    ('gamecenter.snowwar.pve.bot.accuracy.percent', '60', 'SnowWar: how often a snow bandit throws on target.'),
    ('gamecenter.snowwar.pve.bot.aggro.percent', '30', 'SnowWar: how often a snow bandit throws at a nearby player instead of the snowman.'),
    ('gamecenter.snowwar.pve.bot.throw.min.ms', '3000', 'SnowWar: shortest time between two throws of a snow bandit.'),
    ('gamecenter.snowwar.pve.bot.throw.max.ms', '5000', 'SnowWar: longest time between two throws of a snow bandit.')
ON DUPLICATE KEY UPDATE `value` = `value`;
