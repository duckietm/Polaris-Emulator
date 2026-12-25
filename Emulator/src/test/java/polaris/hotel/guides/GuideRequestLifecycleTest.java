package polaris.hotel.guides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.guides.GuideSessionEndedComposer;
import polaris.threading.ThreadPooling;

/** A help request from asking to its end: ignored, cancelled, declined, disconnected, and the kinds of request. */
class GuideRequestLifecycleTest {
    private MockedStatic<Emulator> emulator;
    private MockedStatic<AchievementManager> achievements;
    private final GuideManager manager = new GuideManager();

    @BeforeEach
    void setUp() {
        this.emulator = mockStatic(Emulator.class);
        this.achievements = mockStatic(AchievementManager.class);
        this.emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));
        this.emulator.when(Emulator::getThreading).thenReturn(mock(ThreadPooling.class));
    }

    @AfterEach
    void tearDown() {
        this.achievements.close();
        this.emulator.close();
    }

    private static User user(int id, List<MessageComposer> sent) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        GameClient client = mock(GameClient.class);
        when(user.getClient()).thenReturn(client);
        doAnswer(call -> sent.add(call.getArgument(0))).when(client).sendResponse(any(MessageComposer.class));
        return user;
    }

    private static List<String> names(List<MessageComposer> sent) {
        List<String> names =
                sent.stream().map(message -> message.getClass().getSimpleName()).toList();
        sent.clear();
        return names;
    }

    @Test
    void aRequestTheGuideIgnoresPassesToTheNextOneAndThenEnds() {
        List<MessageComposer> noobSent = new ArrayList<>();
        User noob = user(1, noobSent);
        User first = user(2, new ArrayList<>());
        this.manager.setOnGuide(first, true);
        GuideTour tour = new GuideTour(noob, "help");
        assertTrue(this.manager.findHelper(tour));
        assertSame(first, tour.getHelper());

        User second = user(3, new ArrayList<>());
        this.manager.setOnGuide(second, true);
        int offer = tour.checkSum;
        this.manager.expireOffer(tour, first, offer);
        assertSame(second, tour.getHelper());

        this.manager.expireOffer(tour, first, offer);
        assertSame(second, tour.getHelper(), "an old timer leaves the new offer alone");

        noobSent.clear();
        this.manager.expireOffer(tour, second, tour.checkSum);
        assertTrue(tour.isEnded());
        assertEquals(List.of("GuideSessionErrorComposer"), names(noobSent));
        assertNull(this.manager.getGuideTourByNoob(noob), "nothing keeps the newcomer from asking again");
    }

    @Test
    void anAcceptedRequestDoesNotExpire() {
        User noob = user(1, new ArrayList<>());
        User guide = user(2, new ArrayList<>());
        this.manager.setOnGuide(guide, true);
        GuideTour tour = new GuideTour(noob, "help");
        this.manager.findHelper(tour);
        int offer = tour.checkSum;
        tour.markStarted();

        this.manager.expireOffer(tour, guide, offer);
        this.manager.declineTour(tour);
        assertFalse(tour.isEnded());
        assertSame(guide, tour.getHelper());
    }

    @Test
    void cancellingAWaitingRequestClosesItForBothSides() {
        List<MessageComposer> noobSent = new ArrayList<>();
        List<MessageComposer> guideSent = new ArrayList<>();
        User noob = user(1, noobSent);
        User guide = user(2, guideSent);
        this.manager.setOnGuide(guide, true);
        GuideTour tour = new GuideTour(noob, "help");
        this.manager.findHelper(tour);
        noobSent.clear();
        guideSent.clear();

        this.manager.cancelRequest(tour);

        assertEquals(List.of("GuideSessionDetachedComposer"), names(noobSent), "no question about a helper");
        assertEquals(
                List.of("GuideSessionEndedComposer", "GuideSessionDetachedComposer", "GuideToolsComposer"),
                names(guideSent));
        assertNull(this.manager.getGuideTourByNoob(noob));
        assertTrue(this.manager.findHelper(new GuideTour(noob, "again")), "the guide is free again");
    }

    @Test
    void aGuideWhoLeavesTheHotelShowsAsDisconnected() {
        List<MessageComposer> noobSent = new ArrayList<>();
        User noob = user(1, noobSent);
        User guide = user(2, new ArrayList<>());
        this.manager.setOnGuide(guide, true);
        GuideTour tour = new GuideTour(noob, "help");
        this.manager.findHelper(tour);
        tour.markStarted();
        noobSent.clear();

        this.manager.userLogsOut(guide);

        assertEquals(0, ((GuideSessionEndedComposer) noobSent.getFirst()).getErrorCode());
        assertEquals(0, this.manager.getGuidesCount());

        this.manager.forgetEndedTours(noob);
        assertNull(this.manager.getGuideTourByNoob(noob));
    }

    @Test
    void aGuideForToursOnlyIsNotAskedForInstructionsAndGetsOneOfferAtATime() {
        User guide = user(2, new ArrayList<>());
        this.manager.setOnGuide(guide, true, false);

        assertFalse(this.manager.findHelper(new GuideTour(user(1, new ArrayList<>()), "help")));
        assertTrue(this.manager.findHelper(new GuideTour(user(3, new ArrayList<>()), "tour", GuideTour.TYPE_TOUR)));
        assertFalse(this.manager.findHelper(new GuideTour(user(4, new ArrayList<>()), "tour", GuideTour.TYPE_TOUR)));
    }
}
