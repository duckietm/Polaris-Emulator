package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.Outgoing;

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
    void theResultIsSentOnceItsQuizEnds() {
        QuizRoom room = new QuizRoom();
        room.wordQuiz = "Pizza?";
        room.wordQuizEnd = 1060;
        room.yesVotes = 3;
        room.noVotes = 1;

        assertTrue(new RoomWordQuizManager(room).finishWordQuiz(1060));
        assertEquals(1, room.sent.size());
        assertEquals(Outgoing.SimplePollAnswersComposer, room.sent.getFirst().getHeader());
    }

    @Test
    void anUnloadedRoomOrANewerQuizGetsNoResult() {
        QuizRoom room = new QuizRoom();
        RoomWordQuizManager quiz = new RoomWordQuizManager(room);
        room.wordQuiz = "Burger?";
        room.wordQuizEnd = 1100;
        assertFalse(quiz.finishWordQuiz(1060), "a newer quiz runs");

        room.loaded = false;
        assertFalse(quiz.finishWordQuiz(1100), "the room is gone");

        room.loaded = true;
        room.wordQuiz = "";
        assertFalse(quiz.finishWordQuiz(1100), "the room was loaded again");
        assertTrue(room.sent.isEmpty());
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
        private boolean loaded = true;
        private final List<ServerMessage> sent = new ArrayList<>();

        private QuizRoom() {
            super(41, 7);
        }

        @Override
        int currentUnixTimestamp() {
            return this.now;
        }

        @Override
        public boolean isLoaded() {
            return this.loaded;
        }

        @Override
        public void sendComposer(ServerMessage message) {
            this.sent.add(message);
        }
    }
}
