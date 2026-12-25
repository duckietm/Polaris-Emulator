package polaris.hotel.guides;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.users.User;

public class GuideTour {
    private final User noob;
    private final String helpRequest;
    private final Set<GuideChatMessage> sendMessages = new HashSet<>();
    private final Set<Integer> declinedHelpers = new HashSet<>();
    private final Map<Integer, Long> lastMessageAt = new HashMap<>();

    /** The longest guide chat message, and the shortest wait between two messages of one user. */
    public static final int MAX_MESSAGE_LENGTH = 255;

    public static final long MIN_MESSAGE_INTERVAL_MS = 500;

    /** The most messages one tour keeps: they were collected without a bound. */
    public static final int MAX_STORED_MESSAGES = 500;

    /** What was asked for, as the official client counts it: a tour through the hotel, or instructions. */
    public static final int TYPE_TOUR = 0;

    public static final int TYPE_INSTRUCTIONS = 1;
    private static final int TYPE_NEW_USER_TOUR = 2;

    public int checkSum = 0;
    private final int requestType;
    private User helper;
    private int startTime;
    private int endTime;
    private boolean ended;
    /** A helper accepted and the session ran: only then do the guide achievements count. */
    private volatile boolean started;

    private final AtomicBoolean finished = new AtomicBoolean();
    private GuideRecommendStatus wouldRecommend = GuideRecommendStatus.UNKNOWN;

    public GuideTour(User noob, String helpRequest) {
        this(noob, helpRequest, TYPE_INSTRUCTIONS);
    }

    public GuideTour(User noob, String helpRequest, int requestType) {
        this.noob = noob;
        this.helpRequest = helpRequest;
        this.requestType =
                requestType == TYPE_TOUR || requestType == TYPE_NEW_USER_TOUR ? requestType : TYPE_INSTRUCTIONS;
    }

    public int getRequestType() {
        return this.requestType;
    }

    public boolean isTourRequest() {
        return this.requestType != TYPE_INSTRUCTIONS;
    }

    /**
     * The helper accepted. The achievements of a tour count from here: a request no guide took used to count, so a
     * player could farm them by asking for help while nobody was on duty.
     */
    void markStarted() {
        if (this.started) return;

        this.started = true;

        AchievementManager.progressAchievement(
                this.noob,
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("GuideAdvertisementReader"));
    }

    public boolean isStarted() {
        return this.started;
    }

    /**
     * Writes the tour to the guide tour history, once: when the newcomer gave the recommendation, or when the
     * cleanup drops an ended tour they never answered for.
     */
    public void finish() {
        if (this.finished.compareAndSet(false, true)) {
            GuideTourLog.save(this);
        }
    }

    public User getNoob() {
        return this.noob;
    }

    public String getHelpRequest() {
        return this.helpRequest;
    }

    public User getHelper() {
        return this.helper;
    }

    public void setHelper(User helper) {
        this.helper = helper;
    }

    public void addMessage(GuideChatMessage message) {
        synchronized (this.sendMessages) {
            if (this.sendMessages.size() < MAX_STORED_MESSAGES) this.sendMessages.add(message);
        }
    }

    int messageCount() {
        synchronized (this.sendMessages) {
            return this.sendMessages.size();
        }
    }

    /** Whether the user may send a message now; records it when so. */
    public boolean allowMessage(int userId, long nowMillis) {
        synchronized (this.lastMessageAt) {
            Long last = this.lastMessageAt.get(userId);

            if (last != null && nowMillis - last < MIN_MESSAGE_INTERVAL_MS) return false;

            this.lastMessageAt.put(userId, nowMillis);

            return true;
        }
    }

    public GuideRecommendStatus getWouldRecommend() {
        return this.wouldRecommend;
    }

    public void setWouldRecommend(GuideRecommendStatus wouldRecommend) {
        this.wouldRecommend = wouldRecommend;

        if (this.wouldRecommend == GuideRecommendStatus.YES) {
            AchievementManager.progressAchievement(
                    this.getHelper(),
                    Emulator.getGameEnvironment().getAchievementManager().getAchievement("GuideRecommendation"));
        }
    }

    public void addDeclinedHelper(int userId) {
        this.declinedHelpers.add(userId);
    }

    public boolean hasDeclined(int userId) {
        return this.declinedHelpers.contains(userId);
    }

    public void end() {
        // Ended once: a declined tour without another helper was ended twice and counted twice.
        if (this.ended) return;

        this.ended = true;
        this.endTime = Emulator.getIntUnixTimestamp();

        if (!this.started) return;

        AchievementManager.progressAchievement(
                this.helper,
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("GuideEnrollmentLifetime"));
        AchievementManager.progressAchievement(
                this.helper,
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("GuideRequestHandler"));
        AchievementManager.progressAchievement(
                this.noob, Emulator.getGameEnvironment().getAchievementManager().getAchievement("GuideRequester"));
    }

    public boolean isEnded() {
        return this.ended;
    }

    public int getStartTime() {
        return this.startTime;
    }

    public void setStartTime(int startTime) {
        this.startTime = startTime;
    }

    public int getEndTime() {
        return this.endTime;
    }
}
