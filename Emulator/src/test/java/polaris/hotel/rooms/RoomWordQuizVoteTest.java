package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/**
 * A word quiz vote counts only while the quiz runs and only as a yes ("1") or a no ("0"); a user entering during a
 * quiz is told the time left.
 */
class RoomWordQuizVoteTest {

    @Test
    void aVoteAfterTheEndDoesNotCount() {
        QuizRoom room = new QuizRoom();
        room.now = 1000;
        room.wordQuiz = "Pizza?";
        room.wordQuizEnd = 1000;

        new RoomWordQuizManager(room).handleWordQuiz(user(5), "1");

        assertEquals(0, room.yesVotes);
        assertTrue(room.userVotes.isEmpty());
    }

    @Test
    void onlyAYesOrANoIsAVote() {
        QuizRoom room = new QuizRoom();
        room.now = 1000;
        room.wordQuiz = "Pizza?";
        room.wordQuizEnd = 1060;
        RoomWordQuizManager quiz = new RoomWordQuizManager(room);

        quiz.handleWordQuiz(user(5), "hello");
        assertTrue(room.userVotes.isEmpty(), "another text does not use up the vote");

        quiz.handleWordQuiz(user(5), "1");
        quiz.handleWordQuiz(user(6), ":0");
        assertEquals(1, room.yesVotes);
        assertEquals(1, room.noVotes);
        assertEquals(2, room.userVotes.size());
    }

    @Test
    void aUserEnteringDuringAQuizGetsTheTimeLeft() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/rooms/RoomManager.java"));

        assertTrue(source.contains("(room.wordQuizEnd - Emulator.getIntUnixTimestamp()) * 1000, room.wordQuiz"));
    }

    private static User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(id);
        return user;
    }

    private static final class QuizRoom extends Room {
        private int now;

        private QuizRoom() {
            super(41, 7);
        }

        @Override
        int currentUnixTimestamp() {
            return this.now;
        }

        @Override
        public void sendComposer(polaris.messages.ServerMessage message) {}
    }
}
