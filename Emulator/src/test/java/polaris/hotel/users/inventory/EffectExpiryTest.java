package polaris.hotel.users.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.messages.outgoing.inventory.EffectsListEffectEnableComposer;
import polaris.messages.outgoing.inventory.EffectsListRemoveComposer;
import polaris.messages.outgoing.inventory.UserEffectsListComposer;
import polaris.threading.ThreadPooling;

/** A timed effect ends when its time is over, wherever the user is, and takes one copy of the stack with it. */
class EffectExpiryTest {
    private final GameClient client = mock(GameClient.class);

    private EffectsComponent component(EffectsComponent.UserEffect effect) throws Exception {
        User user = mock(User.class);
        when(user.getClient()).thenReturn(this.client);
        EffectsComponent component = mock(EffectsComponent.class, CALLS_REAL_METHODS);
        Int2ObjectOpenHashMap<EffectsComponent.UserEffect> effects = new Int2ObjectOpenHashMap<>();
        effects.put(effect.effect, effect);
        set(component, "effects", effects);
        set(component, "user", user);
        component.activatedEffect = effect.effect;
        return component;
    }

    private static void set(EffectsComponent component, String name, Object value) throws Exception {
        Field field = EffectsComponent.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(component, value);
    }

    private static EffectsComponent.UserEffect running(int total) {
        EffectsComponent.UserEffect effect = new EffectsComponent.UserEffect(5, 1);
        effect.duration = 3600;
        effect.total = total;
        effect.activationTimestamp = 1_000_000;
        return effect;
    }

    @Test
    void aFinishedEffectTakesOneOfTheStack() throws Exception {
        EffectsComponent.UserEffect effect = running(2);
        EffectsComponent component = component(effect);

        component.expireFinishedEffects(1_003_600);
        component.expireFinishedEffects(1_003_601);

        assertEquals(1, effect.total);
        assertFalse(effect.isActivated());
        assertEquals(0, component.activatedEffect);
        assertTrue(component.effects.containsKey(5));
        verify(this.client, times(1)).sendResponse(any(EffectsListRemoveComposer.class));
    }

    @Test
    void theLastCopyLeavesTheInventory() throws Exception {
        EffectsComponent component = component(running(1));

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, CALLS_REAL_METHODS)) {
            emulator.when(Emulator::getThreading).thenReturn(mock(ThreadPooling.class));
            component.expireFinishedEffects(1_003_600);
        }

        assertFalse(component.effects.containsKey(5));
    }

    @Test
    void aRunningOrPermanentEffectStays() throws Exception {
        EffectsComponent.UserEffect permanent = running(1);
        permanent.duration = 0;
        component(permanent).expireFinishedEffects(9_000_000);
        component(running(1)).expireFinishedEffects(1_003_599);

        verify(this.client, never()).sendResponse(isA(EffectsListRemoveComposer.class));
    }

    @Test
    void theNextRoomKeepsTheRestOfTheTime() throws Exception {
        EffectsComponent component = component(running(1));

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, CALLS_REAL_METHODS)) {
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_003_000);
            assertEquals(5, component.entryEffect());
            assertEquals(600, component.entryEffectDuration());
        }

        component.setCommandEffect(112);
        assertEquals(-1, component.entryEffectDuration());
    }

    @Test
    void theListCarriesTheSecondsLeft() throws Exception {
        EffectsComponent component = component(running(3));
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getInventory().getEffectsComponent()).thenReturn(component);
        EffectsComponent.UserEffect unused = new EffectsComponent.UserEffect(6, 1);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, CALLS_REAL_METHODS)) {
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_003_000);
            ByteBuf packet = new UserEffectsListComposer(user, List.of(running(3), unused))
                    .compose()
                    .get();
            packet.skipBytes(Integer.BYTES + Short.BYTES);
            assertEquals(2, packet.readInt());
            packet.skipBytes(3 * Integer.BYTES);
            assertEquals(2, packet.readInt(), "the copies not running");
            assertEquals(600, packet.readInt(), "seconds left");
            assertFalse(packet.readBoolean());
            packet.skipBytes(4 * Integer.BYTES);
            assertEquals(-1, packet.readInt(), "not running");
        }
    }

    @Test
    void aPermanentEffectStaysPermanentWhenWorn() {
        EffectsComponent.UserEffect permanent = new EffectsComponent.UserEffect(6, 1);
        permanent.duration = 0;
        ByteBuf packet =
                new EffectsListEffectEnableComposer(permanent).compose().get();
        packet.skipBytes(Integer.BYTES + Short.BYTES + 2 * Integer.BYTES);
        assertTrue(packet.readBoolean());
    }
}
