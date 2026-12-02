package polaris.messages.incoming.furnieditor;

import polaris.core.ConfigurationManager;
import polaris.hotel.items.FurnidataWriter;
import polaris.hotel.items.FurnitureTextProvider;

/**
 * Builds the furnidata writer the furni editor handlers share, with retention and the
 * mass-removal guard read from the configuration:
 *
 * <ul>
 *   <li>{@code items.furnidata.edit.backup.keep} (default 3) - backups kept per file
 *   <li>{@code items.furnidata.edit.guard.max_removed} (default 50) and
 *       {@code items.furnidata.edit.guard.max_removed_percent} (default 1) - a write may drop
 *       at most the smaller of the two (at least one entry)
 *   <li>{@code items.furnidata.edit.guard.force} (default false) - disables the guard
 * </ul>
 */
final class FurniEditorWriters {

    private FurniEditorWriters() {}

    static FurnidataWriter forProvider(FurnitureTextProvider provider, ConfigurationManager config) {
        return new FurnidataWriter(
                        provider.getSource(),
                        provider.isSourceDirectory(),
                        provider.getMaxBytes(),
                        config.getInt("items.furnidata.edit.backup.keep", 3))
                .withRemovalGuard(
                        config.getInt("items.furnidata.edit.guard.max_removed", 50),
                        config.getDouble("items.furnidata.edit.guard.max_removed_percent", 1.0),
                        config.getBoolean("items.furnidata.edit.guard.force", false));
    }
}
