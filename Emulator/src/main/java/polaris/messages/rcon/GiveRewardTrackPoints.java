package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.quests.RewardTrack;
import polaris.hotel.quests.RewardTrackManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;

/**
 * Adds points on a reward track to a user, online or offline (a CMS game reward), through the reward track manager
 * as the :rewardpoints command does, so the prizes up to the new total can be claimed as if earned in game. Without
 * a track it is the first active one, as for :rewardpoints. Unknown, disabled and ended tracks are refused. An online
 * user's reward track window follows at once.
 */
public class GiveRewardTrackPoints extends RCONMessage<GiveRewardTrackPoints.GiveRewardTrackPointsJSON> {

    /** The most one call may add, unless {@code rcon.giverewardtrackpoints.max_amount} says otherwise. */
    static final int DEFAULT_MAX_AMOUNT = 1_000_000;

    public GiveRewardTrackPoints() {
        super(GiveRewardTrackPointsJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveRewardTrackPointsJSON json) {
        int maxAmount = RconGrantGuard.parseMaxAmount(Emulator.getConfig()
                .getValue("rcon.giverewardtrackpoints.max_amount", String.valueOf(DEFAULT_MAX_AMOUNT)));
        String validationError = check(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        RewardTrackManager manager = environment.getRewardTrackManager();
        if (manager == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "no active reward track";
            return;
        }

        RewardTrack track = resolve(manager, json.track_id);
        if (track == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = trackError(manager, json.track_id);
            return;
        }

        UserManager users = environment.getUserManager();
        User user = users.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        if (!manager.givePoints(info.getId(), track, json.amount)) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give reward track points";
            return;
        }

        // Looked up again: a user who logged in meanwhile loaded the new total and sees it now.
        User online = users.getUser(info.getId());
        if (online != null && online.getClient() != null) {
            manager.sendRewardTracks(online, false);
        }
        this.message = online != null ? "" : "offline";
    }

    /** The track to give on: the named one, or the first active one when none is named; null when there is none. */
    static RewardTrack resolve(RewardTrackManager manager, String trackId) {
        List<RewardTrack> active = manager.activeTracks();
        if (trackId == null || trackId.isBlank()) {
            return active.isEmpty() ? null : active.get(0);
        }
        RewardTrack track = manager.getTrack(trackId.strip());
        return track != null && active.contains(track) ? track : null;
    }

    /** Why {@link #resolve} found no track. */
    static String trackError(RewardTrackManager manager, String trackId) {
        if (trackId == null || trackId.isBlank()) {
            return "no active reward track";
        }
        // getTrack knows only the enabled tracks: a disabled one reads as unknown.
        return manager.getTrack(trackId.strip()) == null ? "unknown track" : "track is not active";
    }

    /** Why the payload is refused, or null when the points may be given (the track is checked later). */
    static String check(GiveRewardTrackPointsJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        if (json.track_id != null && json.track_id.length() > 64) {
            return "invalid track";
        }
        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    static class GiveRewardTrackPointsJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The track (reward_tracks.id); left out or empty, the first active track. */
        @Size(max = 64, message = "invalid track")
        public String track_id = "";

        /** The points to add, 1 – rcon.giverewardtrackpoints.max_amount (default 1,000,000). */
        public int amount = 0;
    }
}
