package polaris.hotel.quests;

/** One row of `users_quests`: what a user did with one quest. */
public final class UserQuestProgress {
    private final int questId;
    /** Written under the manager's lock, read by the save that runs later on a worker. */
    private volatile int progress;

    private volatile boolean accepted;
    private volatile int acceptedAt;
    private volatile int completedAt;
    private final Object storeLock = new Object();

    public UserQuestProgress(int questId, int progress, boolean accepted, int acceptedAt, int completedAt) {
        this.questId = questId;
        this.progress = progress;
        this.accepted = accepted;
        this.acceptedAt = acceptedAt;
        this.completedAt = completedAt;
    }

    /** Held while the row is written, so a write that waited never puts older values over newer ones. */
    Object storeLock() {
        return this.storeLock;
    }

    public int getQuestId() {
        return this.questId;
    }

    public int getProgress() {
        return this.progress;
    }

    public void setProgress(int progress) {
        this.progress = Math.max(0, progress);
    }

    public boolean isAccepted() {
        return this.accepted;
    }

    public void setAccepted(boolean accepted, int now) {
        this.accepted = accepted;
        this.acceptedAt = accepted ? now : this.acceptedAt;
    }

    public int getAcceptedAt() {
        return this.acceptedAt;
    }

    public boolean isCompleted() {
        return this.completedAt > 0;
    }

    public int getCompletedAt() {
        return this.completedAt;
    }

    public void setCompletedAt(int completedAt) {
        this.completedAt = completedAt;
    }
}
