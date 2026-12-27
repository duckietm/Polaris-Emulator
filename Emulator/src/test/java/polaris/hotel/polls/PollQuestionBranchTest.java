package polaris.hotel.polls;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.messages.ServerMessage;

/**
 * The client reads choice 0 as "no follow-up", so a follow-up on the first answer was never asked. Choices and the
 * choice a follow-up names go out one higher together, so the stored rows keep their meaning.
 */
class PollQuestionBranchTest {

    @Test
    void everyChoiceKeepsItsFollowUpAndTheFirstOneCanHaveOne() throws Exception {
        PollQuestion main = question(1, 0, 1, "a:Yes;b:No");
        main.addSubQuestion(question(2, 1, 0, "x:X"));
        main.addSubQuestion(question(3, 1, 1, "y:Y"));
        ServerMessage message = new ServerMessage(1);
        main.serialize(message);

        ByteBuf packet = message.get();
        try {
            packet.skipBytes(6);
            Wire wire = read(packet);
            assertEquals(1, wire.category, "a main question's own number is untouched");
            assertEquals(List.of(1, 2), wire.choices);
            assertEquals(2, packet.readInt());
            assertEquals(1, read(packet).category, "min_selections 0 follows the first choice");
            assertEquals(2, read(packet).category, "min_selections 1 still follows the second");
        } finally {
            packet.release();
        }
    }

    @Test
    void theStoredOptionsDoNotChange() throws Exception {
        assertArrayEquals(
                new String[] {"a", "Yes"},
                question(1, 0, 1, "a:Yes;b:No").options.get(0));
    }

    private record Wire(int category, List<Integer> choices) {}

    private static Wire read(ByteBuf packet) {
        packet.skipBytes(12);
        readString(packet);
        int category = packet.readInt();
        packet.readInt();
        int count = packet.readInt();
        List<Integer> choices = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            readString(packet);
            readString(packet);
            choices.add(packet.readInt());
        }
        return new Wire(category, choices);
    }

    private static String readString(ByteBuf packet) {
        int length = packet.readUnsignedShort();
        return packet.readCharSequence(length, StandardCharsets.UTF_8).toString();
    }

    private static PollQuestion question(int id, int parentId, int minSelections, String options) throws SQLException {
        ResultSet set = mock(ResultSet.class);
        when(set.getInt("id")).thenReturn(id);
        when(set.getInt("parent_id")).thenReturn(parentId);
        when(set.getInt("type")).thenReturn(1);
        when(set.getInt("min_selections")).thenReturn(minSelections);
        when(set.getInt("order")).thenReturn(id);
        when(set.getString("question")).thenReturn("Question " + id);
        when(set.getString("options")).thenReturn(options);
        return new PollQuestion(set);
    }
}
