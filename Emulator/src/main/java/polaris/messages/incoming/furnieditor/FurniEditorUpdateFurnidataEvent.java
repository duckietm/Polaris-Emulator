package polaris.messages.incoming.furnieditor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.items.FurnidataEntry;
import polaris.hotel.items.FurnidataEntryBuilder;
import polaris.hotel.items.FurnidataLock;
import polaris.hotel.items.FurnidataWriter;
import polaris.hotel.items.FurnitureTextProvider;
import polaris.hotel.items.Item;
import polaris.hotel.items.editor.FurniEditorRepository;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.furnieditor.FurniEditorResultComposer;
import polaris.messages.outgoing.furniture.FurnitureDataReloadComposer;

/**
 * Incoming handler 10046 — admin saves a furni name/description in the editor.
 *
 * Flow: permission check → rate-limit → resolve classname from item_id →
 * under FurnidataLock: FurnidataWriter.write → FurnitureTextProvider.reindexFromSource →
 * broadcast FurnitureDataReloadComposer (10047) → audit log → respond.
 */
public class FurniEditorUpdateFurnidataEvent extends MessageHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(FurniEditorUpdateFurnidataEvent.class);

    /** Rate-limit: min milliseconds between successive calls per admin user id. */
    private static final long RATE_LIMIT_MS = 1_000L;

    /** Per-admin last-call timestamp map. */
    private static final Map<Integer, Long> LAST_CALL = new ConcurrentHashMap<>();

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();

        // 1. Permission check
        if (!user.hasPermission(Permission.ACC_CATALOGFURNI)) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "No permission"));
            return;
        }

        // 2. Rate-limit per admin
        int adminId = user.getUserInfo().getId();
        long now = System.currentTimeMillis();
        Long last = LAST_CALL.get(adminId);
        if (last != null && (now - last) < RATE_LIMIT_MS) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Too many requests"));
            return;
        }
        LAST_CALL.put(adminId, now);

        // 3. Read packet
        int itemId = this.packet.readInt();
        JsonObject json;
        try {
            json = JsonParser.parseString(this.packet.readString()).getAsJsonObject();
        } catch (Exception e) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Invalid JSON data"));
            return;
        }

        if (itemId <= 0) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Invalid item ID"));
            return;
        }

        String name = json.has("name") ? json.get("name").getAsString() : null;
        String description = json.has("description") ? json.get("description").getAsString() : null;

        // Optional structural block: xdim, ydim, height, canstandon, cansiton,
        // canlayon. Lets the editor push items_base values into the furnidata
        // when the DB is the side that is right. Edit-only: never creates.
        FurnidataStructurePayload structure = FurnidataStructurePayload.parse(json);
        if (!structure.valid()) {
            this.client.sendResponse(new FurniEditorResultComposer(false, structure.error));
            return;
        }

        boolean textEdit = name != null || description != null;
        if (!textEdit && structure.isEmpty()) {
            this.client.sendResponse(
                    new FurniEditorResultComposer(false, "No name, description or structure provided"));
            return;
        }

        // 4. Resolve classname from item_id
        String classname = classnameForItem(itemId);
        if (classname == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Item not found"));
            return;
        }

        // 5. Write + reindex + broadcast under the shared lock
        FurnitureTextProvider provider = Emulator.getGameEnvironment().getFurnitureTextProvider();

        if (provider == null || provider.getSource() == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Furnidata source not configured"));
            return;
        }
        if (provider.isSourceReadOnly()) {
            this.client.sendResponse(new FurniEditorResultComposer(
                    false, "Furnidata is downloaded from a URL (items.furnidata.path): edit it on the web server"));
            return;
        }

        // Capture old values (before write) for the audit log
        String oldName = provider.getName(classname);
        // description is not indexed in the provider — treat as empty string for audit
        String oldDesc = "";

        // FurnidataWriter.write() calls FurnitureTextProvider.sanitize() internally;
        // pass the raw values here and use them also for the audit log.
        String safeName = (name != null) ? name : "";
        String safeDesc = (description != null) ? description : "";

        boolean written;
        boolean created = false;
        boolean structureWritten = false;
        List<FurnidataEntry> delta;

        ConfigurationManager config = Emulator.getConfig();
        FurnidataLock.LOCK.lock();
        try {
            FurnidataWriter writer = FurniEditorWriters.forProvider(provider, config);
            written = textEdit && writer.write(classname, safeName, safeDesc);
            if (textEdit && !written) {
                // Upsert: no furnidata entry for this classname yet → create a
                // complete one seeded from items_base (id = sprite id).
                Item item = Emulator.getGameEnvironment().getItemManager().getItem(itemId);
                if (item == null) {
                    this.client.sendResponse(new FurniEditorResultComposer(false, "Item not found"));
                    return;
                }
                String createTier = config.getValue("items.furnidata.create_tier", "custom");
                String entry = FurnidataEntryBuilder.build(
                        item, FurnitureTextProvider.sanitize(safeName), FurnitureTextProvider.sanitize(safeDesc));
                FurnidataWriter.CreateResult cr =
                        writer.create(item.getName(), item.getSpriteId(), item.getType(), entry, createTier);
                switch (cr) {
                    case CREATED:
                        created = true;
                        written = true;
                        break;
                    case ALREADY_EXISTS:
                        // entry already present (race / no-op edit) — apply the edit and treat as success
                        writer.write(classname, safeName, safeDesc);
                        written = true;
                        break;
                    case ID_COLLISION:
                        this.client.sendResponse(
                                new FurniEditorResultComposer(false, "Sprite id already used by another classname"));
                        return;
                    default:
                        this.client.sendResponse(
                                new FurniEditorResultComposer(false, "Failed to create furnidata entry"));
                        return;
                }
            }

            if (!structure.isEmpty()) {
                structureWritten = writer.writeStructure(classname, structure.rawValues);
                if (!structureWritten && !textEdit) {
                    this.client.sendResponse(new FurniEditorResultComposer(
                            false, "No furnidata entry carries those fields, or nothing changed"));
                    return;
                }
            }

            delta = provider.reindexFromSource();

            // Names travel as a delta. Structural fields do not: clients only
            // pick them up by reloading the furnidata, so hint that instead.
            if (structureWritten) {
                broadcastToAll(
                        new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_RELOAD_HINT, List.of()));
            } else if (!delta.isEmpty()) {
                int deltaCap = Integer.parseInt(config.getValue("items.furnidata.delta.cap", "500"));
                FurnitureDataReloadComposer composer = (delta.size() > deltaCap)
                        ? new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_RELOAD_HINT, List.of())
                        : new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_DELTA, delta);
                broadcastToAll(composer);
            }
        } catch (FurnidataWriter.MassRemovalException e) {
            LOGGER.error(
                    "FurniEditorUpdateFurnidataEvent: refused furnidata write for '{}': {}", classname, e.getMessage());
            this.client.sendResponse(new FurniEditorResultComposer(false, e.getMessage()));
            return;
        } catch (java.io.IOException e) {
            LOGGER.error("FurniEditorUpdateFurnidataEvent: furnidata write for '{}' failed", classname, e);
            this.client.sendResponse(new FurniEditorResultComposer(false, "Write failed"));
            return;
        } finally {
            FurnidataLock.LOCK.unlock();
        }

        // 5b. Auto-mirror the new display name into items_base.public_name (DB) so the
        //     server-side fallback (Item.getFullName) and the editor's read-only
        //     "Public Name" field stay in sync with the furnidata edit. Only when a
        //     name was actually supplied (description-only edits must not blank it).
        //     Kept outside FurnidataLock (independent DB write, like the audit log).
        if (name != null) {
            try {
                new FurniEditorRepository(Emulator.getDatabase().getDataSource())
                        .updatePublicName(itemId, FurnitureTextProvider.sanitize(safeName));
                // Refresh the in-memory Item cache (Item.fullName) in place — no restart needed.
                Emulator.getGameEnvironment().getItemManager().loadItems();
            } catch (Exception e) {
                LOGGER.warn("Failed to mirror furnidata name into items_base.public_name for item {}", itemId, e);
            }
        }

        // 6. Audit log (outside lock — DB write, not latency-sensitive). The
        //    table records texts only; a structural write is logged below.
        if (textEdit) {
            FurnidataAuditLog.record(
                    adminId,
                    classname,
                    created ? "create" : "edit",
                    oldName != null ? oldName : "",
                    FurnitureTextProvider.sanitize(safeName),
                    oldDesc,
                    FurnitureTextProvider.sanitize(safeDesc));
        }

        // 7. Respond success
        this.client.sendResponse(new FurniEditorResultComposer(true, "Furnidata updated", itemId));
        LOGGER.info(
                "FurniEditorUpdateFurnidataEvent: admin {} updated furnidata for classname '{}' (item {}){}",
                adminId,
                classname,
                itemId,
                structureWritten ? " structure " + structure.rawValues : "");
    }

    /**
     * Resolves the item_name (classname) from items_base for a given item id.
     * Kept static so FurniEditorRevertFurnidataEvent can reuse it.
     *
     * @return the classname string, or {@code null} if not found or on error.
     */
    public static String classnameForItem(int itemId) {
        try {
            return new FurniEditorRepository(Emulator.getDatabase().getDataSource())
                    .findClassname(itemId)
                    .orElse(null);
        } catch (Exception e) {
            LOGGER.warn("classnameForItem: failed to query items_base for id {}", itemId, e);
        }
        return null;
    }

    private static void broadcastToAll(FurnitureDataReloadComposer composer) {
        for (User user :
                Emulator.getGameEnvironment().getUserManager().getOnlineUsers().values()) {
            if (user.getClient() != null) {
                user.getClient().sendResponse(composer);
            }
        }
    }
}
