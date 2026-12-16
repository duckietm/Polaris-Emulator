package polaris.hotel.users.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;

/** Activating a timed effect again while it runs must not restart its timer. */
class EffectActivationTimerTest {

    private static EffectsComponent component(EffectsComponent.UserEffect effect) throws Exception {
        EffectsComponent component = mock(EffectsComponent.class, CALLS_REAL_METHODS);
        Field field = EffectsComponent.class.getDeclaredField("effects");
        field.setAccessible(true);
        Int2ObjectOpenHashMap<EffectsComponent.UserEffect> effects = new Int2ObjectOpenHashMap<>();
        effects.put(effect.effect, effect);
        field.set(component, effects);
        return component;
    }

    @Test
    void aRunningEffectKeepsItsStart() throws Exception {
        EffectsComponent.UserEffect effect = new EffectsComponent.UserEffect(5, 1);
        effect.duration = 3600;
        effect.total = 1;
        effect.activationTimestamp = 1_000_000;

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, CALLS_REAL_METHODS)) {
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_003_000);

            component(effect).activateEffect(5);
        }

        assertEquals(1_000_000, effect.activationTimestamp);
    }

    @Test
    void anUnstartedEffectStartsNow() throws Exception {
        EffectsComponent.UserEffect effect = new EffectsComponent.UserEffect(5, 1);
        effect.duration = 3600;
        effect.total = 1;
        effect.activationTimestamp = -1;

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, CALLS_REAL_METHODS)) {
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_003_000);

            component(effect).activateEffect(5);
        }

        assertEquals(1_003_000, effect.activationTimestamp);
    }
}
