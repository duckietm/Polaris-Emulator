package polaris.threading.runnables;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.GiftCurrency;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionGift;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.items.CurrencyPresentOpenedComposer;

/** A gift may hold credits, duckets or another currency: whoever opens it gets them, and the client is told what it was. */
class OpenGiftCurrencyTest {

    private static InteractionGift gift(String data) {
        return new InteractionGift(1, 7, mock(Item.class), data, 0, 0);
    }

    @Test
    void aGiftReadsItsCurrencyFromItsData() {
        assertEquals(
                new GiftCurrency(GiftCurrency.CREDITS, 500),
                gift(new GiftCurrency(GiftCurrency.CREDITS, 500).giftData("hi")).getCurrency());
        assertNull(gift("1\t55\t0\t0\t0\thi\t0\t0\t1").getCurrency(), "a furni gift holds none");
        assertNull(gift("1\t55\t0\t0\t0\thi").getCurrency(), "an older gift without the later fields");
    }

    @Test
    void creditsAndPointsGoToWhoeverOpensIt() {
        User user = mock(User.class);

        OpenGift.giveCurrency(user, new GiftCurrency(GiftCurrency.CREDITS, 500));
        OpenGift.giveCurrency(user, new GiftCurrency(GiftCurrency.DUCKETS, 100));
        OpenGift.giveCurrency(user, new GiftCurrency(5, 20));

        verify(user).giveCredits(500, "economy.gift.credits");
        verify(user).givePoints(0, 100, "economy.gift.currency");
        verify(user).givePoints(5, 20, "economy.gift.currency");
    }

    @Test
    void theOpenedMessageSaysCurrencyAndEndsWithTheAmount() {
        ByteBuf payload = new CurrencyPresentOpenedComposer(new GiftCurrency(GiftCurrency.DUCKETS, 100))
                .compose()
                .get();
        String text = payload.toString(StandardCharsets.UTF_8);

        assertTrue(text.contains("Duckets"));
        assertEquals(100, payload.getInt(payload.writerIndex() - 4));
    }

    @Test
    void openingAGiftHandsOutItsCurrency() throws Exception {
        String open = Files.readString(Path.of("src/main/java/polaris/threading/runnables/OpenGift.java"));

        assertTrue(open.contains("giveCurrency(this.user, currency);"));
        assertTrue(open.contains("new CurrencyPresentOpenedComposer(currency)"));
    }
}
