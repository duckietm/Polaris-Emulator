package polaris.hotel.rooms;

import java.util.List;
import polaris.hotel.users.User;
import polaris.messages.outgoing.polls.infobus.SimplePollAnswerComposer;
import polaris.messages.outgoing.polls.infobus.SimplePollAnswersComposer;
import polaris.messages.outgoing.polls.infobus.SimplePollStartComposer;
import polaris.threading.ThreadPooling;

/**
 * Manages word quizzes/polls within a room.
 */
public class RoomWordQuizManager {
    private final Room room;

    public RoomWordQuizManager(Room room) {
        this.room = room;
    }

    /**
     * Handles a user's quiz answer.
     */
    public void handleWordQuiz(User user, String answer) {
        synchronized (this.room.userVotes) {
            // Only during the quiz and only a yes or a no: a vote after the end still counted, and any other text
            // was sent to the room as an answer and used up the user's vote.
            answer = answer.replace(":", "");
            if (!this.room.wordQuiz.isEmpty()
                    && this.hasActiveWordQuiz()
                    && (answer.equals("0") || answer.equals("1"))
                    && !this.hasVotedInWordQuiz(user)) {
                if (answer.equals("0")) {
                    this.room.noVotes++;
                } else {
                    this.room.yesVotes++;
                }

                this.room.sendComposer(new SimplePollAnswerComposer(
                                user.getUserInfo().getId(), answer, this.room.noVotes, this.room.yesVotes)
                        .compose());
                this.room.userVotes.add(user.getUserInfo().getId());
            }
        }
    }

    /**
     * Starts a word quiz.
     */
    public void startWordQuiz(String question, int duration) {
        if (duration <= 0) return;
        if (!this.hasActiveWordQuiz()) {
            this.room.wordQuiz = question;
            this.room.noVotes = 0;
            this.room.yesVotes = 0;
            this.room.userVotes.clear();
            this.room.wordQuizEnd = this.room.currentUnixTimestamp() + (duration / 1000);
            this.room.sendComposer(new SimplePollStartComposer(duration, question).compose());
            this.scheduleFinish(this.room.wordQuizEnd, duration);
        }
    }

    private void scheduleFinish(int quizEnd, int duration) {
        ThreadPooling threading = polaris.WiredPlatform.threading();
        if (threading != null) {
            threading.run(() -> this.finishWordQuiz(quizEnd), duration);
        }
    }

    /**
     * Tells the room the result of the quiz that ended at {@code quizEnd}. Nothing is sent when the room was
     * unloaded meanwhile (its question is cleared) or when a newer quiz has taken the place of this one.
     *
     * @return whether the result was sent
     */
    boolean finishWordQuiz(int quizEnd) {
        synchronized (this.room.userVotes) {
            if (this.room.wordQuizEnd != quizEnd
                    || this.room.wordQuiz == null
                    || this.room.wordQuiz.isEmpty()
                    || !this.room.isLoaded()) {
                return false;
            }

            this.room.sendComposer(new SimplePollAnswersComposer(this.room.noVotes, this.room.yesVotes).compose());
            return true;
        }
    }

    /**
     * Checks if there is an active word quiz.
     */
    public boolean hasActiveWordQuiz() {
        return this.room.currentUnixTimestamp() < this.room.wordQuizEnd;
    }

    /**
     * Checks if a user has voted in the current quiz.
     */
    public boolean hasVotedInWordQuiz(User user) {
        return this.room.userVotes.contains(user.getUserInfo().getId());
    }

    /**
     * Resets the quiz state.
     */
    public void reset() {
        this.room.wordQuiz = "";
        this.room.yesVotes = 0;
        this.room.noVotes = 0;
        this.room.userVotes.clear();
    }

    // Getters and setters for backward compatibility
    public String getWordQuiz() {
        return this.room.wordQuiz;
    }

    public void setWordQuiz(String wordQuiz) {
        this.room.wordQuiz = wordQuiz;
    }

    public int getNoVotes() {
        return this.room.noVotes;
    }

    public void setNoVotes(int noVotes) {
        this.room.noVotes = noVotes;
    }

    public int getYesVotes() {
        return this.room.yesVotes;
    }

    public void setYesVotes(int yesVotes) {
        this.room.yesVotes = yesVotes;
    }

    public int getWordQuizEnd() {
        return this.room.wordQuizEnd;
    }

    public void setWordQuizEnd(int wordQuizEnd) {
        this.room.wordQuizEnd = wordQuizEnd;
    }

    public List<Integer> getUserVotes() {
        return this.room.userVotes;
    }
}
