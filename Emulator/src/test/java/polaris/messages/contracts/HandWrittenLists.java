package polaris.messages.contracts;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A list the server writes out by hand: a count spelled as a number in the source, then that many items one after
 * another, with no loop. On the wire it is the list the client reads, so it is described as one before the two
 * sides are compared. A count of 0 is the same case with no items.
 */
final class HandWrittenLists {
    private HandWrittenLists() {}

    private record Walk(List<WireSchema> fields, int end) {}

    /**
     * {@code written} with every hand-written list turned into a list, wherever {@code read} has a list in that
     * place. Fields the rule does not apply to are left as they are, for the comparison to judge.
     */
    static List<WireSchema> rolled(List<WireSchema> read, List<WireSchema> written) {
        Walk walk = walk(read, written, 0, false);
        List<WireSchema> result = new ArrayList<>(walk.fields());
        result.addAll(written.subList(walk.end(), written.size()));
        return result;
    }

    /**
     * Follows {@code read} through {@code written} from {@code start}. A strict walk is one item of a hand-written
     * list: it gives up, with null, when the written fields run out or a list in it cannot be told apart.
     */
    private static Walk walk(List<WireSchema> read, List<WireSchema> written, int start, boolean strict) {
        List<WireSchema> fields = new ArrayList<>();
        int position = start;
        for (WireSchema field : read) {
            if (position >= written.size()) {
                if (strict) return null;
                break;
            }
            WireSchema candidate = written.get(position);
            if (field instanceof ListSchema list && candidate instanceof ListSchema loop) {
                fields.add(new ListSchema(loop.countType(), rolled(list.item(), loop.item())));
                position++;
                continue;
            }
            Walk items = field instanceof ListSchema list ? items(list, written, position) : null;
            if (items != null) {
                fields.addAll(items.fields());
                position = items.end();
                continue;
            }
            if (strict && field instanceof ListSchema) return null;
            fields.add(candidate);
            position++;
        }
        return new Walk(fields, position);
    }

    /** The list a literal count at {@code position} opens, or null when what follows is not that many items. */
    private static Walk items(ListSchema list, List<WireSchema> written, int position) {
        if (!(written.get(position) instanceof ScalarSchema count)
                || count.literal() == null
                || count.literal() < 0
                || !count.type().equals(list.countType())) {
            return null;
        }
        // With no items there is nothing written to describe one: the item is the one the client reads.
        List<WireSchema> item = list.item();
        int end = position + 1;
        for (int index = 0; index < count.literal(); index++) {
            Walk next = walk(list.item(), written, end, true);
            if (next == null) return null;
            // Every item has to be written the same way, or only the first would be compared with the client.
            if (index > 0 && !shape(next.fields()).equals(shape(item))) return null;
            if (index == 0) item = next.fields();
            end = next.end();
        }
        return new Walk(List.of(new ListSchema(list.countType(), item)), end);
    }

    private static List<String> shape(List<WireSchema> fields) {
        return fields.stream().map(HandWrittenLists::shape).toList();
    }

    private static String shape(WireSchema field) {
        return switch (field) {
            case ScalarSchema scalar -> scalar.type();
            case ListSchema list -> "list<" + list.countType() + ":" + shape(list.item()) + ">";
            case OptionalSchema optional -> "optional<" + optional.controller() + ":" + shape(optional.fields()) + ">";
            case VariantSchema variant -> {
                Map<String, List<String>> branches = new TreeMap<>();
                variant.branches().forEach((key, branch) -> branches.put(key, shape(branch)));
                yield "variant<" + variant.discriminator() + ":" + branches + ">";
            }
        };
    }
}
