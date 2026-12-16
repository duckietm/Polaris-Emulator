package polaris.messages.incoming.polls;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.polls.Poll;
import polaris.hotel.polls.PollQuestion;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserBadge;
import polaris.hotel.users.inventory.BadgesComponent;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.users.AddUserBadgeComposer;
import polaris.messages.outgoing.wired.WiredRewardAlertComposer;

public class AnswerPollEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(AnswerPollEvent.class);
    private static final int MAX_ANSWER_COUNT = 20;
    private static final int MAX_ANSWER_PART_LENGTH = 255;
    private static final int MAX_COMBINED_ANSWER_LENGTH = 2048;
    // polls_answers.answer is a varchar(255): a longer checkbox answer was refused by the database, so the answer
    // and the poll's badge were lost.
    private static final int MAX_STORED_ANSWER_LENGTH = 255;

    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int pollId = this.packet.readInt();
        int questionId = this.packet.readInt();
        int count = this.packet.readInt();
        if (count <= 0 || count > MAX_ANSWER_COUNT) {
            return;
        }

        // One string per selected answer (checkbox questions send several).
        StringBuilder answer = new StringBuilder();
        for (int i = 0; i < count; i++) {
            String answers = this.packet.readString();
            if (answers == null || answers.length() > MAX_ANSWER_PART_LENGTH) {
                return;
            }

            answer.append(":").append(answers);
            if (answer.length() > MAX_COMBINED_ANSWER_LENGTH) {
                return;
            }
        }

        if (answer.length() <= 0) return;

        if (pollId == 0 && questionId <= 0) {
            Room room = this.client.getUser().getUserInfo().getCurrentRoom();
            if (room != null) {
                room.handleWordQuiz(this.client.getUser(), answer.toString());
            }
            return;
        }

        answer = new StringBuilder(answer.substring(1));
        if (answer.length() > MAX_STORED_ANSWER_LENGTH) answer.setLength(MAX_STORED_ANSWER_LENGTH);

        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null || room.getPollId() != pollId) {
            return;
        }

        Poll poll = Emulator.getGameEnvironment().getPollManager().getPoll(pollId);

        // Only a question of this poll is stored: any id was written, and sending just the last question's id was
        // enough for the badge.
        if (poll != null && poll.hasQuestion(questionId)) {
            int userId = this.client.getUser().getUserInfo().getId();
            Set<Integer> answered = new HashSet<>();

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO polls_answers(poll_id, user_id, question_id, answer) VALUES(?, ?, ?, ?) ON DUPLICATE KEY UPDATE answer=VALUES(answer)")) {
                    statement.setInt(1, pollId);
                    statement.setInt(2, userId);
                    statement.setInt(3, questionId);
                    statement.setString(4, answer.toString());
                    statement.execute();
                }

                // The questions this user has answered so far, for the badge check below.
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT question_id FROM polls_answers WHERE poll_id = ? AND user_id = ?")) {
                    statement.setInt(1, pollId);
                    statement.setInt(2, userId);
                    try (ResultSet set = statement.executeQuery()) {
                        while (set.next()) answered.add(set.getInt("question_id"));
                    }
                }
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
                return;
            }

            // The badge needs every main question answered, not only the last one: sending the last question's id
            // alone was enough. Sub-questions are left out, since they are only asked after some answers.
            if (poll.lastQuestionId == questionId && hasAnsweredEveryQuestion(poll, answered)) {
                if (poll.badgeReward.length() > 0) {
                    if (!this.client
                            .getUser()
                            .getInventory()
                            .getBadgesComponent()
                            .hasBadge(poll.badgeReward)) {
                        UserBadge badge = BadgesComponent.createBadge(poll.badgeReward, this.client.getUser());
                        if (badge != null) {
                            this.client.sendResponse(new AddUserBadgeComposer(badge));
                            this.client.sendResponse(
                                    new WiredRewardAlertComposer(WiredRewardAlertComposer.REWARD_RECEIVED_BADGE));
                        }
                    } else {
                        this.client.sendResponse(
                                new WiredRewardAlertComposer(WiredRewardAlertComposer.REWARD_ALREADY_RECEIVED));
                    }
                }
            }
        }
    }

    static boolean hasAnsweredEveryQuestion(Poll poll, Set<Integer> answered) {
        for (PollQuestion question : poll.getQuestions()) {
            if (!answered.contains(question.id)) return false;
        }

        return true;
    }
}
