package polaris.messages.contracts;

import java.util.List;
import java.util.Map;

sealed interface WireSchema permits ScalarSchema, ListSchema, OptionalSchema, VariantSchema {}

/** {@code literal} is the number the source writes for this field, or null when the value comes from the data. */
record ScalarSchema(String type, String name, Integer literal) implements WireSchema {
    ScalarSchema(String type, String name) {
        this(type, name, null);
    }
}

record ListSchema(String countType, List<WireSchema> item) implements WireSchema {
    ListSchema {
        item = List.copyOf(item);
    }
}

record OptionalSchema(String controller, List<WireSchema> fields) implements WireSchema {
    OptionalSchema {
        fields = List.copyOf(fields);
    }
}

record VariantSchema(String discriminator, Map<String, List<WireSchema>> branches) implements WireSchema {
    VariantSchema {
        branches = branches.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
    }
}
