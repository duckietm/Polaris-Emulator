package polaris.hotel.pets;

import java.util.function.UnaryOperator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.messages.incoming.catalog.CheckPetNameEvent;
import polaris.messages.outgoing.catalog.PetNameErrorComposer;

/**
 * The names a new pet may get, wherever it comes from: within the hotel's length limits, letters and digits only and
 * unchanged by the word filter, like a name {@link PetRenaming} accepts. The codes are those of
 * {@link PetNameErrorComposer}, which the pet package window uses as well.
 */
public final class PetNameRules {
    private PetNameRules() {}

    /** Why {@code user} may not give a new pet this name, or {@link PetNameErrorComposer#NAME_OK}. */
    public static int check(String name, User user, GameEnvironment environment) {
        return check(name, wordFilter(user, environment));
    }

    static int check(String name, UnaryOperator<String> wordFilter) {
        int status = PetRenaming.validate(
                name, CheckPetNameEvent.PET_NAME_LENGTH_MINIMUM, CheckPetNameEvent.PET_NAME_LENGTH_MAXIMUM, wordFilter);

        return switch (status) {
            case PetRenaming.OK -> PetNameErrorComposer.NAME_OK;
            case PetRenaming.NAME_TOO_SHORT -> PetNameErrorComposer.NAME_TO_SHORT;
            case PetRenaming.NAME_TOO_LONG -> PetNameErrorComposer.NAME_TO_LONG;
            case PetRenaming.INVALID_CHARACTERS -> PetNameErrorComposer.FORBIDDEN_CHAR;
            default -> PetNameErrorComposer.FORBIDDEN_WORDS;
        };
    }

    /** What the refusal names: the limit that was passed or the characters that are not allowed; else empty. */
    public static String detail(int error, String name) {
        if (error == PetNameErrorComposer.NAME_TO_LONG) {
            return Integer.toString(CheckPetNameEvent.PET_NAME_LENGTH_MAXIMUM);
        }
        if (error == PetNameErrorComposer.NAME_TO_SHORT) {
            return Integer.toString(CheckPetNameEvent.PET_NAME_LENGTH_MINIMUM);
        }
        if (error != PetNameErrorComposer.FORBIDDEN_CHAR || name == null) {
            return "";
        }

        StringBuilder refused = new StringBuilder();
        name.codePoints().filter(c -> !Character.isLetterOrDigit(c)).distinct().forEach(refused::appendCodePoint);
        return refused.toString();
    }

    private static UnaryOperator<String> wordFilter(User user, GameEnvironment environment) {
        if (environment == null || environment.getWordFilter() == null) return null;

        return value -> environment.getWordFilter().filter(value, user);
    }
}
