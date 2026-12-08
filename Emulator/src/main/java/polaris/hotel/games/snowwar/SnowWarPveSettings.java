package polaris.hotel.games.snowwar;

import java.util.function.ToIntBiFunction;

/**
 * Hotel settings of the cooperative "Snowman defence" mode (emulator_settings
 * {@code gamecenter.snowwar.pve.*}), read once per match and kept in range.
 */
public record SnowWarPveSettings(
        int gameLengthSeconds,
        int waves,
        int enemiesBase,
        int enemiesPerWave,
        int enemiesPerPlayer,
        int enemiesMax,
        int snowmanHitPoints,
        int botHealth,
        int botAccuracyPercent,
        int botAggroPercent,
        int botThrowMinTicks,
        int botThrowMaxTicks,
        int waveDelayTicks) {

    public static SnowWarPveSettings read(ToIntBiFunction<String, Integer> setting) {
        int throwMin =
                msToTicks(clamp(setting.applyAsInt("gamecenter.snowwar.pve.bot.throw.min.ms", 3000), 500, 60_000));
        int throwMax =
                msToTicks(clamp(setting.applyAsInt("gamecenter.snowwar.pve.bot.throw.max.ms", 5000), 500, 60_000));
        return new SnowWarPveSettings(
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.game.length.seconds", 300), 60, 1800),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.waves", 5), 1, 20),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.wave.enemies.base", 2), 1, 12),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.wave.enemies.step", 1), 0, 6),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.wave.enemies.per.player", 1), 0, 6),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.wave.enemies.max", 10), 1, 16),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.snowman.hitpoints", 25), 1, 500),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.bot.health", 2), 1, SnowWarConstants.INITIAL_HEALTH),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.bot.accuracy.percent", 60), 0, 100),
                clamp(setting.applyAsInt("gamecenter.snowwar.pve.bot.aggro.percent", 30), 0, 100),
                Math.min(throwMin, throwMax),
                Math.max(throwMin, throwMax),
                msToTicks(clamp(setting.applyAsInt("gamecenter.snowwar.pve.wave.delay.seconds", 5), 1, 60) * 1000));
    }

    /** Bots of a wave: more each wave and for each extra player, up to the cap. */
    public int enemiesForWave(int wave, int players) {
        int count = this.enemiesBase
                + (Math.max(1, wave) - 1) * this.enemiesPerWave
                + (Math.max(1, players) - 1) * this.enemiesPerPlayer;
        return clamp(count, 1, this.enemiesMax);
    }

    /** Milliseconds as game ticks (one tick is 150 ms). */
    static int msToTicks(int ms) {
        return Math.max(1, ms / SnowWarConstants.SERVER_TICK_MS);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
