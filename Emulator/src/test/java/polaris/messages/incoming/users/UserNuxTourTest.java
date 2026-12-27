package polaris.messages.incoming.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.core.TextsManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.NewUserGift;
import polaris.hotel.users.NewIdentityPolicy;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.hotelway.nux.NewUserGiftComposer;

/** The new user tour: step by step, resumed where the player left it, then the gift, then the lobby. */
class UserNuxTourTest {
    private static final int STEPS = UserNuxEvent.keys.size();

    private final List<MessageComposer> sent = new ArrayList<>();
    private final List<NewUserGift> gifts = new ArrayList<>();
    private MockedStatic<Emulator> emulator;
    private ConfigurationManager configuration;
    private User user;
    private UserStats stats;

    @BeforeEach
    void setUp() {
        this.emulator = mockStatic(Emulator.class);
        this.configuration = mock(ConfigurationManager.class);
        TextsManager texts = mock(TextsManager.class);
        GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        this.emulator.when(Emulator::getConfig).thenReturn(this.configuration);
        this.emulator.when(Emulator::getTexts).thenReturn(texts);
        this.emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
        when(texts.getValue(anyString())).thenAnswer(call -> call.getArgument(0));
        when(environment.getItemManager().getNewUserGifts()).thenReturn(this.gifts);
        when(this.configuration.getBoolean("hotel.nux.gifts.enabled")).thenReturn(true);
        this.gifts.add(mock(NewUserGift.class));

        GameClient client = mock(GameClient.class);
        doAnswer(call -> this.sent.add(call.getArgument(0))).when(client).sendResponse(any(MessageComposer.class));
        this.stats = mock(UserStats.class, CALLS_REAL_METHODS);
        this.stats.nuxStep = 1;
        this.user = mock(User.class);
        when(this.user.getClient()).thenReturn(client);
        when(this.user.getUserStats()).thenReturn(this.stats);
        when(this.user.noobStatus()).thenReturn(NewIdentityPolicy.NEW_IDENTITY);
    }

    @AfterEach
    void tearDown() {
        this.emulator.close();
    }

    @Test
    void anotherRoomDoesNotSkipTheStepOnScreen() {
        UserNuxEvent.handleRoomEntry(this.user);
        UserNuxEvent.handleRoomEntry(this.user);

        assertEquals(1, this.sent.size());
        assertFalse(this.stats.nux, "one step is not the whole tour");
    }

    @Test
    void aNewConnectionRepeatsTheStepThatWasNotAnswered() {
        UserNuxEvent.handleRoomEntry(this.user);
        UserNuxEvent.handle(this.user);
        this.stats.restartNuxStep();

        assertEquals(2, this.stats.nuxStep);
        this.stats.restartNuxStep();
        assertEquals(2, this.stats.nuxStep, "a login without a tour room does not walk the tour back");
    }

    @Test
    void theGiftFollowsTheTourAndStaysOpenUntilTaken() {
        this.finishTour();

        assertTrue(this.stats.nux);
        assertFalse(this.stats.nuxReward);
        assertEquals(STEPS + 1, this.sent.size());
        assertTrue(this.sent.getLast() instanceof NewUserGiftComposer);
        assertTrue(this.stats.nuxStep > 1, "a finished tour is told apart from one ended before the steps were stored");

        UserNuxEvent.handle(this.user);
        assertTrue(this.sent.getLast() instanceof NewUserGiftComposer, "offered again, not taken");
    }

    @Test
    void withoutGiftsTheLobbyFollowsTheTour() {
        when(this.configuration.getBoolean("hotel.nux.gifts.enabled")).thenReturn(false);
        this.finishTour();

        assertEquals(STEPS + 1, this.sent.size());
        assertTrue(this.stats.nuxReward, "gifts switched on later are not offered to players of today");
    }

    @Test
    void anOldAccountIsNotOfferedTheLobby() {
        when(this.user.noobStatus()).thenReturn(NewIdentityPolicy.OLD_IDENTITY);
        UserNuxEvent.offerLobby(this.user);

        assertTrue(this.sent.isEmpty());
    }

    @Test
    void aTourTheHotelResetStartsOver() {
        this.stats.nuxStep = STEPS + 1;
        UserNuxEvent.handleRoomEntry(this.user);

        assertEquals(2, this.stats.nuxStep);
        assertFalse(this.stats.nux);
    }

    private void finishTour() {
        UserNuxEvent.handleRoomEntry(this.user);
        for (int answer = 0; answer < STEPS; answer++) UserNuxEvent.handle(this.user);
    }
}
