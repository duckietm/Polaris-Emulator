package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.util.Optional;
import java.util.function.IntPredicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.modtool.HousekeepingAuditLog;
import polaris.hotel.permissions.TemporaryRanks;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;

/**
 * Gives a user a rank for a while (a CMS reward such as VIP for 30 days), the way :perm rank and housekeeping do:
 * the timer goes into {@code user_temporary_ranks} ({@link TemporaryRanks}) and the rank is set through
 * {@link UserManager#setRank(int, int, int, String, String)}, which refreshes an online user (badge, effect,
 * permissions, perks). When the time is up the user gets their rank from before back.
 *
 * <p>The hotel's own flows cap the rank at the giver's rank; RCON has no giver, so the rank is capped by
 * {@code rcon.givetemporaryrank.max_rank} (default {@value #DEFAULT_MAX_RANK}, VIP in the default ranks: no staff
 * rank). A user whose own rank is above that ceiling is not touched, nor is one who already has the rank or a higher
 * one. Giving the rank that is already running for the user adds the time to it.
 */
public class GiveTemporaryRank extends RCONMessage<GiveTemporaryRank.GiveTemporaryRankJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveTemporaryRank.class);

    /** The highest rank id RCON may give for a while unless the config says otherwise: no staff rank. */
    public static final int DEFAULT_MAX_RANK = 2;

    /** A temporary rank lasts at most a year, as in housekeeping. */
    public static final int MAX_DURATION_SECONDS = 365 * 24 * 3600;

    static final String VIA = TemporaryRanks.VIA_PREFIX + " rcon";

    public GiveTemporaryRank() {
        super(GiveTemporaryRankJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveTemporaryRankJSON json) {
        int maxRank = parseMaxRank(
                Emulator.getConfig().getValue("rcon.givetemporaryrank.max_rank", String.valueOf(DEFAULT_MAX_RANK)));
        GameEnvironment environment = Emulator.getGameEnvironment();
        String validationError = check(
                json, maxRank, rankId -> environment.getPermissionsManager().rankExists(rankId));
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        UserManager userManager = environment.getUserManager();
        User user = userManager.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        int currentRankId = info.getRank() != null ? info.getRank().getId() : 1;
        Optional<TemporaryRanks.Row> running = TemporaryRanks.find(info.getId());
        // A second temporary rank still ends on the rank from before the first.
        int previousRankId = running.map(TemporaryRanks.Row::previousRankId).orElse(currentRankId);

        String targetError = checkTarget(previousRankId, currentRankId, json.rank, maxRank);
        if (targetError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = targetError;
            return;
        }

        int now = WiredPlatform.unixTimestamp();
        int expiresAt = expiresAt(running.orElse(null), json.rank, json.duration, now);

        try {
            TemporaryRanks.give(info.getId(), json.rank, previousRankId, expiresAt, 0, "rcon", "rcon");
            userManager.setRank(info.getId(), json.rank, 0, "rcon", VIA);
        } catch (Exception e) {
            LOGGER.error("Could not give a temporary rank over RCON", e);
            restore(info.getId(), running.orElse(null));
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give temporary rank";
            return;
        }

        HousekeepingAuditLog.log(
                0,
                "rcon",
                "user.set_rank",
                info.getId(),
                "fromRankId=" + currentRankId + " rankId=" + json.rank + " until=" + expiresAt + " via=rcon",
                "");

        // setRank refreshed the user if they were online at that moment.
        this.message = userManager.getUser(info.getId()) != null ? "" : "offline";
    }

    /** Puts back the timer that ran before a failed change, or drops the half-written one. */
    private static void restore(int userId, TemporaryRanks.Row running) {
        try {
            if (running == null) {
                TemporaryRanks.clear(userId);
            } else {
                TemporaryRanks.give(
                        userId,
                        running.rankId(),
                        running.previousRankId(),
                        running.expiresAt(),
                        0,
                        running.setByName(),
                        running.reason());
            }
        } catch (RuntimeException e) {
            LOGGER.error("Could not restore the temporary rank of user {}", userId, e);
        }
    }

    /**
     * When the rank ends: {@code duration} from now, or, when the same rank is already running, added to the time it
     * has left. Never more than {@link #MAX_DURATION_SECONDS} from now.
     */
    static int expiresAt(TemporaryRanks.Row running, int rankId, int duration, int now) {
        long from = running != null && running.rankId() == rankId ? Math.max(now, running.expiresAt()) : now;
        return (int) Math.min(from + duration, (long) now + MAX_DURATION_SECONDS);
    }

    /**
     * Why the user may not get the rank: their own rank (before any temporary one) is above what RCON may give, or
     * they already have this rank or a higher one (a temporary rank never demotes).
     */
    static String checkTarget(int previousRankId, int currentRankId, int rankId, int maxRank) {
        if (previousRankId > maxRank || currentRankId > maxRank) {
            return "user rank exceeds rcon ceiling";
        }

        if (previousRankId >= rankId || currentRankId > rankId) {
            return "user already has this rank";
        }

        return null;
    }

    /** Why the payload is refused, or null when it may be given (the user is looked up later). */
    static String check(GiveTemporaryRankJSON json, int maxRank, IntPredicate rankExists) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        error = SetRankRequestGuard.validate(json.user_id, json.rank, maxRank, rankExists);
        if (error != null) {
            return error;
        }

        return RconGrantGuard.validatePositiveAmount(json.duration, MAX_DURATION_SECONDS, "duration");
    }

    /** The configured ceiling, or {@link #DEFAULT_MAX_RANK} when it is missing or not a positive number. */
    static int parseMaxRank(String rawValue) {
        try {
            int value = Integer.parseInt(rawValue.strip());
            return value > 0 ? value : DEFAULT_MAX_RANK;
        } catch (Exception e) {
            return DEFAULT_MAX_RANK;
        }
    }

    static class GiveTemporaryRankJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The rank id to give (permission_ranks.id), at most rcon.givetemporaryrank.max_rank. */
        @Positive(message = "invalid rank")
        public int rank = -1;

        /** How long, in seconds, at most a year. */
        @Positive(message = "invalid duration")
        public int duration = -1;
    }
}
