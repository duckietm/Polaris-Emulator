package polaris.messages.incoming.furnieditor;

import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.items.FurnidataWriter;
import polaris.hotel.items.editor.FurniEditorRepository;
import polaris.hotel.items.editor.FurniEditorRepository.AuditEntry;

public final class FurnidataAuditLog {
    private static final Logger LOGGER = LoggerFactory.getLogger(FurnidataAuditLog.class);

    private FurnidataAuditLog() {}

    private static FurniEditorRepository repository() {
        return new FurniEditorRepository(Emulator.getDatabase().getDataSource());
    }

    /**
     * The editor's 'create' rows, for {@link FurnidataWriter#revertEntry}: a lookup failure
     * reads as "never created", so a revert then never removes the entry.
     */
    static FurnidataWriter.CreateLog createLog() {
        return classname -> {
            try {
                return repository().lastCreateTimestamp(classname);
            } catch (Exception e) {
                LOGGER.warn("Failed to read furnidata_edit_log for '{}'", classname, e);
                return OptionalLong.empty();
            }
        };
    }

    public static void record(
            int userId,
            String classname,
            String action,
            String oldName,
            String newName,
            String oldDesc,
            String newDesc) {
        try {
            repository()
                    .recordAudit(new AuditEntry(
                            userId,
                            classname,
                            action,
                            oldName,
                            newName,
                            oldDesc,
                            newDesc,
                            Emulator.getIntUnixTimestamp()));
        } catch (Exception e) {
            LOGGER.error("Failed to write furnidata_edit_log", e);
        }
    }
}
