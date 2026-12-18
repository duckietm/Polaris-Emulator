package polaris.hotel.wiredui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The inputs of a Wired UI window. The client sends the short input name ({@code primary}, {@code key_space},
 * {@code yes}); the full identifier a wf_trg_ui_input listens for is the window's prefix, a dot and that name
 * ({@code confirmation.primary}, {@code keyboard.key_space}, {@code cutscene.question1.yes}).
 */
public final class WiredUIInputs {
    public static final String PRIMARY = "primary";
    public static final String SECONDARY = "secondary";
    public static final String CLOSE = "close";

    /** At most this many identifiers in one wf_trg_ui_input. */
    public static final int MAX_TRIGGER_INPUTS = 10;

    private static final Pattern IDENTIFIER_SHAPE = Pattern.compile("^(?:"
            + "(?:notification|warning|confirmation)\\.(?:primary|secondary|close)"
            + "|keyboard\\.key_(?:[a-su-z0-9]|enter|space|left|up|right|down)"
            + "|cutscene\\.[a-z0-9_]{1,40}\\.[a-z0-9_]{1,40}"
            + ")$");

    private WiredUIInputs() {}

    /** The input names the window can send. */
    public static Set<String> inputNames(WiredUIData data) {
        Set<String> names = new LinkedHashSet<>();
        if (data == null) return names;
        switch (data.type()) {
            case WiredUIType.NOTIFICATION, WiredUIType.WARNING, WiredUIType.CONFIRMATION -> {
                names.add(PRIMARY);
                if (data.hasSecondary()) names.add(SECONDARY);
                names.add(CLOSE);
            }
            case WiredUIType.KEYBOARD -> names.addAll(WiredUIKeys.inputNames(data.keys, data.bindWasd()));
            case WiredUIType.CUTSCENE -> names.addAll(optionInputNames(data.options));
            default -> {}
        }
        return names;
    }

    /** Whether the window can send {@code inputName}. */
    public static boolean accepts(WiredUIData data, String inputName) {
        return inputName != null && inputNames(data).contains(inputName);
    }

    /** The full identifiers of the window's inputs, as the trigger editor offers them. */
    public static List<String> identifiers(WiredUIData data) {
        List<String> identifiers = new ArrayList<>();
        if (data == null) return identifiers;
        if (data.type() == WiredUIType.CUTSCENE && data.identifier().isEmpty()) return identifiers;
        String prefix = data.inputPrefix();
        for (String name : inputNames(data)) identifiers.add(prefix + "." + name);
        return identifiers;
    }

    /** The full identifier of {@code inputName} on the window. */
    public static String identifier(WiredUIData data, String inputName) {
        return data.inputPrefix() + "." + inputName;
    }

    /** An option's input name: its id, or its 1-based position when the id is empty. */
    static List<String> optionInputNames(List<WiredUIOption> options) {
        List<String> names = new ArrayList<>();
        if (options == null) return names;
        for (int i = 0; i < options.size(); i++) {
            String id = options.get(i).id();
            names.add(id.isEmpty() ? String.valueOf(i + 1) : id);
        }
        return names;
    }

    /** Whether {@code identifier} is shaped like an identifier some window could send. */
    public static boolean isIdentifierShape(String identifier) {
        return identifier != null && IDENTIFIER_SHAPE.matcher(identifier).matches();
    }

    /**
     * The identifiers of a wf_trg_ui_input's tab separated string param, or null when they are not 1 to
     * {@link #MAX_TRIGGER_INPUTS} distinct, well shaped identifiers.
     */
    public static List<String> parseTriggerInputs(String stringParam) {
        if (stringParam == null || stringParam.isEmpty()) return null;
        String[] parts = stringParam.split("\t", -1);
        if (parts.length > MAX_TRIGGER_INPUTS) return null;
        Set<String> identifiers = new LinkedHashSet<>();
        for (String part : parts) {
            if (!isIdentifierShape(part) || !identifiers.add(part)) return null;
        }
        return List.copyOf(identifiers);
    }
}
