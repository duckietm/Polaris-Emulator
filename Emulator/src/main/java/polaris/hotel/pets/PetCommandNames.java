package polaris.hotel.pets;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a player's client calls the pet commands. The training buttons and the players say the command in the language
 * of the hotel's texts ({@code pet.command.<id>}), which only the client has; the server knows the names in
 * {@code pet_commands_data}. Both are understood.
 */
public final class PetCommandNames {
    public static final PetCommandNames NONE = new PetCommandNames(Map.of());

    static final int MAX_NAMES = 100;
    static final int MAX_NAME_LENGTH = 50;

    private final Map<Integer, String> names;

    private PetCommandNames(Map<Integer, String> names) {
        this.names = names;
    }

    /** Reads one {@code id=name} per line; lines that are not that are left out. */
    public static PetCommandNames parse(String text) {
        if (text == null || text.isEmpty()) return NONE;

        Map<Integer, String> names = new HashMap<>();
        for (String line : text.split("\n", MAX_NAMES + 1)) {
            int separator = line.indexOf('=');
            if (separator <= 0 || names.size() >= MAX_NAMES) continue;

            String name = normalize(line.substring(separator + 1));
            if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) continue;

            try {
                names.put(Integer.parseInt(line.substring(0, separator)), name);
            } catch (NumberFormatException _) {
                continue;
            }
        }

        return names.isEmpty() ? NONE : new PetCommandNames(Map.copyOf(names));
    }

    /**
     * The command said to a pet of {@code level}, or null. Two commands may carry the same translation ("Kom hier" is
     * both 3 and 18 in Dutch): the first one the pet has learned is taken, else the first of them.
     */
    public PetCommand find(List<PetCommand> commands, String said, int level) {
        String text = normalize(said);
        PetCommand tooHard = null;

        for (PetCommand command : commands) {
            if (command == null || !this.isCalled(command, text)) continue;
            if (command.level <= level) return command;
            if (tooHard == null) tooHard = command;
        }

        return tooHard;
    }

    private boolean isCalled(PetCommand command, String text) {
        return text.equalsIgnoreCase(command.key) || text.equalsIgnoreCase(this.names.get(command.id));
    }

    private static String normalize(String text) {
        return text.trim().replaceAll("\\s+", " ");
    }
}
