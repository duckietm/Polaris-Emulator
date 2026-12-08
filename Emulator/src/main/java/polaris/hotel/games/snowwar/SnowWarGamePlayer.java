package polaris.hotel.games.snowwar;

import polaris.hotel.games.snowwar.objects.SnowWarAvatarObject;
import polaris.hotel.users.User;

/**
 * A participant of one SnowWar match.
 */
public class SnowWarGamePlayer {

    private final User user;
    private final String botName;
    private final String botLook;
    private final String botGender;
    private final int userId;
    private final int objectId;
    private final int teamId;

    private volatile SnowWarAvatarObject avatar;
    private volatile boolean stageReady = false;
    private volatile boolean playAgain = false;
    private volatile long lastActionTime = System.currentTimeMillis();
    private volatile boolean idleWarned = false;

    public SnowWarGamePlayer(User user, int objectId, int teamId) {
        this.user = user;
        this.botName = null;
        this.botLook = null;
        this.botGender = null;
        this.userId = user.getUserInfo().getId();
        this.objectId = objectId;
        this.teamId = teamId;
    }

    /**
     * A bot of the cooperative mode: no hotel user behind it. {@code botId}
     * is negative, so it can never be a real user's id.
     */
    SnowWarGamePlayer(int botId, int objectId, int teamId, String name, String look, String gender) {
        this.user = null;
        this.botName = name;
        this.botLook = look;
        this.botGender = gender;
        this.userId = botId;
        this.objectId = objectId;
        this.teamId = teamId;
    }

    public boolean isBot() {
        return this.user == null;
    }

    public String getName() {
        return this.user == null ? this.botName : this.user.getUserInfo().getUsername();
    }

    public String getLook() {
        return this.user == null ? this.botLook : this.user.getUserInfo().getLook();
    }

    public String getGender() {
        return this.user == null
                ? this.botGender
                : this.user.getUserInfo().getGender().name().toUpperCase();
    }

    /** The hotel user; {@code null} for a bot. */
    public User getUser() {
        return this.user;
    }

    public int getUserId() {
        return this.userId;
    }

    public int getObjectId() {
        return this.objectId;
    }

    public int getTeamId() {
        return this.teamId;
    }

    public SnowWarAvatarObject getAvatar() {
        return this.avatar;
    }

    public void setAvatar(SnowWarAvatarObject avatar) {
        this.avatar = avatar;
    }

    public boolean isStageReady() {
        return this.stageReady;
    }

    public void setStageReady(boolean stageReady) {
        this.stageReady = stageReady;
    }

    public boolean isPlayAgain() {
        return this.playAgain;
    }

    public void setPlayAgain(boolean playAgain) {
        this.playAgain = playAgain;
    }

    public long getLastActionTime() {
        return this.lastActionTime;
    }

    public boolean isIdleWarned() {
        return this.idleWarned;
    }

    public void setIdleWarned(boolean idleWarned) {
        this.idleWarned = idleWarned;
    }

    /** Any input from the player (walk, throw, make a snowball, chat) counts as activity. */
    public void markActive(long now) {
        this.lastActionTime = now;
        this.idleWarned = false;
    }

    public SnowWarAttributes getAttributes() {
        return SnowWarPlayers.get(this.userId);
    }
}
