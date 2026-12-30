package polaris.messages.outgoing.hotelview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/** AIR's BonusRareInfo: product name, class id, credits one rare costs, credits still to buy. */
class BonusRareComposerTest {

    @Test
    void showsTheBalanceUnlessBoughtCreditsAreGiven() {
        UserInfo info = mock(UserInfo.class);
        when(info.getBonusRarePoints()).thenReturn(30);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        when(configuration.getValue(anyString(), anyString())).thenReturn("bag");
        when(configuration.getInt("hotelview.promotional.reward.id", 0)).thenReturn(11);
        when(configuration.getInt("hotelview.promotional.points", 120)).thenReturn(100);

        try (var emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getConfig).thenReturn(configuration);

            assertEquals(List.of("bag", 11, 100, 70), read(new BonusRareComposer(user)));
            assertEquals(
                    List.of("bag", 22, 120, 5),
                    read(new BonusRareComposer(user, new BonusRareComposer.BoughtCredits(22, 120, 5))));
        }
    }

    private static List<Object> read(BonusRareComposer composer) {
        ByteBuf buffer = composer.compose().get();
        buffer.readInt();
        buffer.readShort();
        String name = buffer.readCharSequence(buffer.readShort(), StandardCharsets.UTF_8)
                .toString();
        return List.of(name, buffer.readInt(), buffer.readInt(), buffer.readInt());
    }
}
