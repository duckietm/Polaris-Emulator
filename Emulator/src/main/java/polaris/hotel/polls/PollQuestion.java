package polaris.hotel.polls;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import polaris.messages.ISerialize;
import polaris.messages.ServerMessage;

public class PollQuestion implements ISerialize, Comparable<PollQuestion> {

    public final int id;

    public final int parentId;

    public final int type;

    public final String question;

    public final Map<Integer, String[]> options;

    public final int minSelections;

    public final int order;

    private ArrayList<PollQuestion> subQuestions;

    public PollQuestion(ResultSet set) throws SQLException {
        this.id = set.getInt("id");
        this.parentId = set.getInt("parent_id");
        this.type = set.getInt("type");
        this.question = set.getString("question");
        this.minSelections = set.getInt("min_selections");
        this.order = set.getInt("order");

        this.options = new HashMap<>();
        this.subQuestions = new ArrayList<>();

        String opts = set.getString("options");

        if (this.type == 1 || this.type == 2) {
            for (int i = 0; i < opts.split(";").length; i++) {
                this.options.put(i, new String[] {
                    opts.split(";")[i].split(":")[0], opts.split(";")[i].split(":")[1]
                });
            }
        }
    }

    public boolean hasSubQuestion(int id) {
        for (PollQuestion subQuestion : this.subQuestions) {
            if (subQuestion.id == id) {
                return true;
            }
        }

        return false;
    }

    public void addSubQuestion(PollQuestion pollQuestion) {
        this.subQuestions.add(pollQuestion);
    }

    /**
     * The number the client matches a follow-up question on. The official client counts the choices from 1 and reads
     * 0 as "no follow-up", while the hotel's follow-up questions name their choice from 0 (min_selections). Both go
     * out one higher, so every stored follow-up keeps the choice it had and the first choice can have one too.
     */
    static int wireChoice(int choice) {
        return choice + 1;
    }

    @Override
    public void serialize(ServerMessage message) {
        message.appendInt(this.id);
        message.appendInt(this.order);
        message.appendInt(this.type);
        message.appendString(this.question);
        message.appendInt(this.parentId > 0 ? wireChoice(this.minSelections) : this.minSelections);
        message.appendInt(0);
        message.appendInt(this.options.size());

        if (this.type == 1 || this.type == 2) {
            for (Map.Entry<Integer, String[]> set : this.options.entrySet()) {
                message.appendString(set.getValue()[0]);
                message.appendString(set.getValue()[1]);
                message.appendInt(wireChoice(set.getKey()));
            }
        }

        if (this.parentId <= 0) {
            Collections.sort(this.subQuestions);
            message.appendInt(this.subQuestions.size());

            for (PollQuestion q : this.subQuestions) {
                q.serialize(message);
            }
        }
    }

    @Override
    public int compareTo(PollQuestion o) {
        return this.order - o.order;
    }
}
