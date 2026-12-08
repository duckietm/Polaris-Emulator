package polaris.hotel.games.snowwar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SnowWarPveSettingsTest {

    @Test
    void usesTheDefaultsWhenTheHotelSetsNothing() {
        SnowWarPveSettings settings = SnowWarPveSettings.read((key, fallback) -> fallback);

        assertEquals(300, settings.gameLengthSeconds());
        assertEquals(5, settings.waves());
        assertEquals(25, settings.snowmanHitPoints());
        assertEquals(2, settings.botHealth());
        assertEquals(60, settings.botAccuracyPercent());
        // 3000 ms and 5000 ms in 150 ms ticks.
        assertEquals(20, settings.botThrowMinTicks());
        assertEquals(33, settings.botThrowMaxTicks());
        assertEquals(33, settings.waveDelayTicks());
    }

    @Test
    void keepsEverySettingInRange() {
        Map<String, Integer> values = Map.of(
                "gamecenter.snowwar.pve.waves", 999,
                "gamecenter.snowwar.pve.snowman.hitpoints", -4,
                "gamecenter.snowwar.pve.bot.health", 99,
                "gamecenter.snowwar.pve.bot.accuracy.percent", 250,
                "gamecenter.snowwar.pve.game.length.seconds", 1,
                "gamecenter.snowwar.pve.bot.throw.min.ms", 9000,
                "gamecenter.snowwar.pve.bot.throw.max.ms", 1000);
        SnowWarPveSettings settings = SnowWarPveSettings.read(values::getOrDefault);

        assertEquals(20, settings.waves());
        assertEquals(1, settings.snowmanHitPoints());
        assertEquals(SnowWarConstants.INITIAL_HEALTH, settings.botHealth());
        assertEquals(100, settings.botAccuracyPercent());
        assertEquals(60, settings.gameLengthSeconds());
        assertTrue(settings.botThrowMinTicks() <= settings.botThrowMaxTicks(), "a swapped range is put right");
    }

    @Test
    void wavesGrowWithTheWaveAndThePlayersUpToTheCap() {
        SnowWarPveSettings settings = SnowWarPveSettings.read((key, fallback) -> fallback);

        assertEquals(2, settings.enemiesForWave(1, 1));
        assertEquals(3, settings.enemiesForWave(2, 1));
        assertEquals(5, settings.enemiesForWave(2, 3));
        assertEquals(10, settings.enemiesForWave(20, 8));
    }
}
