package polaris.hotel.livecam;

/**
 * Turns a chat line into made-up words, like the Sims' Simlish: the viewer sees that someone talks, how much and
 * with which tone (a final '?' or '!'), never what. The same line always gives the same gibberish.
 */
public final class LivecamGibberish {

    static final int MAX_LENGTH = 100;

    private static final String[] SYLLABLES = {
        "sul", "dag", "nib", "wab", "zib", "fre", "boo", "lub", "vad", "ish", "glo", "mur", "pla", "noo", "zor", "kee",
        "ba", "ro", "shu", "wee", "dib", "gor", "tik", "oom", "fla", "ze", "nu", "bop", "yay", "mib"
    };

    private LivecamGibberish() {}

    public static String of(String text) {
        if (text == null || text.isBlank()) {
            return "...";
        }
        String trimmed = text.strip();
        StringBuilder out = new StringBuilder();
        long seed = trimmed.hashCode() * 0x9E3779B97F4A7C15L;
        for (String word : trimmed.split("\\s+")) {
            int letters =
                    (int) word.codePoints().filter(Character::isLetterOrDigit).count();
            if (letters == 0) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            int start = out.length();
            while (out.length() - start < Math.min(letters, 12)) {
                seed = seed * 6364136223846793005L + 1442695040888963407L;
                out.append(SYLLABLES[(int) ((seed >>> 33) % SYLLABLES.length)]);
            }
            if (out.length() >= MAX_LENGTH) {
                break;
            }
        }
        if (out.length() == 0) {
            out.append("...");
        }
        if (out.length() > MAX_LENGTH - 1) {
            out.setLength(MAX_LENGTH - 1);
        }
        char last = trimmed.charAt(trimmed.length() - 1);
        if (last == '?' || last == '!' || last == '.') {
            out.append(last);
        }
        return out.toString();
    }
}
