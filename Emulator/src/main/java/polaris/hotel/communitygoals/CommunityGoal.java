package polaris.hotel.communitygoals;

/**
 * One community goal of {@code community_goals}. {@code levelThresholds} are the
 * total scores that raise the community level and {@code rewardUserLimits} the
 * {@code rewardUserLimits} array of the official {@code CommunityGoalProgress}
 * packet: how many players each level rewards.
 *
 * <p>A goal with {@code voteOptions} is the "versus" goal of the AIR client
 * ({@code CommunityGoalVsModeWidget}): its level, remaining score and percentage
 * follow {@code voteLead}, the votes for the second option minus those for the first,
 * and are negative while the first option leads. {@code level_thresholds} are then the
 * leads that move the needle one step.
 */
public record CommunityGoal(
        int id,
        String code,
        int totalScore,
        int[] levelThresholds,
        int[] rewardUserLimits,
        int[] voteOptions,
        int expiresAt,
        int voteLead,
        String contributionSource) {

    /** {@code contribution_source}: every credit spent in the shop adds one point. */
    public static final String SOURCE_CREDITS = "credits";

    public CommunityGoal(
            int id,
            String code,
            int totalScore,
            int[] levelThresholds,
            int[] rewardUserLimits,
            int[] voteOptions,
            int expiresAt) {
        this(id, code, totalScore, levelThresholds, rewardUserLimits, voteOptions, expiresAt, 0, "");
    }

    /** Whether players vote for one of two sides instead of filling a tiered goal. */
    public boolean isVersus() {
        return this.voteOptions.length > 0;
    }

    /** Whether credits spent in the shop count; a versus goal only counts its votes. */
    public boolean countsShopCredits() {
        return !this.isVersus() && SOURCE_CREDITS.equals(this.contributionSource);
    }

    /** The highest level the community reached; negative while the first option of a versus goal leads. */
    public int highestAchievedLevel() {
        return this.side() * this.reachedLevel();
    }

    private int reachedLevel() {
        int level = 0;

        for (int threshold : this.levelThresholds) {
            if (this.meterScore() >= threshold) level++;
        }

        return level;
    }

    /** What moves the meter: the total of a tiered goal, the lead of a versus goal whoever has it. */
    private int meterScore() {
        return this.isVersus() ? Math.abs(this.voteLead) : this.totalScore;
    }

    private int side() {
        return this.isVersus() && this.voteLead < 0 ? -1 : 1;
    }

    /** The score still missing for the next level, or 0 once every level is done; it has the sign of the leading side. */
    public int scoreRemainingUntilNextLevel() {
        int level = this.reachedLevel();

        if (level >= this.levelThresholds.length) return 0;

        return this.side() * Math.max(0, this.levelThresholds[level] - this.meterScore());
    }

    /**
     * How far the community walked from the previous level to the next one, 0..100. A versus goal past its last
     * level answers 0: the client would move the needle on from there.
     */
    public int percentCompletionTowardsNextLevel() {
        int level = this.reachedLevel();

        if (level >= this.levelThresholds.length) return this.isVersus() ? 0 : 100;

        int previous = level == 0 ? 0 : this.levelThresholds[level - 1];
        int span = this.levelThresholds[level] - previous;

        if (span <= 0) return 100;

        return Math.max(0, Math.min(100, (int) (((this.meterScore() - previous) * 100L) / span)));
    }

    public boolean hasVoteOption(int optionId) {
        for (int option : this.voteOptions) {
            if (option == optionId) return true;
        }

        return false;
    }
}
