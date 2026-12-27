package polaris.hotel.modtool;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * The lines a reporter picked, found back in the hotel's own chat log. A reporter's client sends only a user and a
 * text, which it could make up, so a picked line is never evidence by itself: it highlights the logged line it names,
 * and one the log does not know is left out.
 */
public final class ModToolEvidence {
    private ModToolEvidence() {}

    /**
     * @param log    the chat log, newest first
     * @param picked the lines the reporter picked, null or empty when none were
     * @param shown  what users saw of a logged text: the log keeps it as it was typed, before the word filter
     * @return the log with the newest line of each picked user and text highlighted
     */
    public static List<ModToolChatLog> highlight(
            List<ModToolChatLog> log, List<ModToolChatLog> picked, UnaryOperator<String> shown) {
        List<ModToolChatLog> lines = new ArrayList<>(log);

        if (picked == null) return lines;

        for (ModToolChatLog wanted : picked) {
            if (wanted.message == null || wanted.message.isBlank()) continue;

            for (int i = 0; i < lines.size(); i++) {
                ModToolChatLog line = lines.get(i);

                if (line.highlighted
                        || line.userId != wanted.userId
                        || !isSameText(line.message, wanted.message, shown)) {
                    continue;
                }

                lines.set(i, new ModToolChatLog(line.timestamp, line.userId, line.username, line.message, true));
                break;
            }
        }

        return lines;
    }

    private static boolean isSameText(String logged, String wanted, UnaryOperator<String> shown) {
        if (logged == null) return false;

        String text = wanted.trim();

        return logged.trim().equals(text) || shown.apply(logged).trim().equals(text);
    }
}
