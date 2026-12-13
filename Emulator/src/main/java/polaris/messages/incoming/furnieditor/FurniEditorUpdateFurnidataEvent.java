package polaris.messages.incoming.furnieditor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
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

    /** One editor save: the item, the new texts (null when not sent) and the structural fields. */
    private record EditRequest(int itemId, String name, String description, FurnidataStructurePayload structure) {
        boolean textEdit() {
            return this.name != null || this.description != null;
        }
    }

    /** What the write under the lock did. */
    private record WriteOutcome(boolean created, boolean structureWritten) {}

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();

        if (!this.passesGates(user)) return;

        int adminId = user.getUserInfo().getId();

        EditRequest request = this.readRequest();
        if (request == null) return;

        // 4. Resolve classname from item_id
        String classname = classnameForItem(request.itemId());
        if (classname == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Item not found"));
            return;
        }

        // 5. Write + reindex + broadcast under the shared lock
        FurnitureTextProvider provider = Emulator.getGameEnvironment().getFurnitureTextProvider();

        if (!this.isWritable(provider)) return;

        // Capture old values (before write) for the audit log
        String oldName = provider.getName(classname);
        // description is not indexed in the provider — treat as empty string for audit
        String oldDesc = "";

        // FurnidataWriter.write() calls FurnitureTextProvider.sanitize() internally;
        // pass the raw values here and use them also for the audit log.
        String safeName = (request.name() != null) ? request.name() : "";
        String safeDesc = (request.description() != null) ? request.description() : "";

        WriteOutcome outcome = this.write(provider, classname, request, safeName, safeDesc);
        if (outcome == null) return;

        if (request.name() != null) mirrorPublicName(request.itemId(), safeName);

        // 6. Audit log (outside lock — DB write, not latency-sensitive). The
        //    table records texts only; a structural write is logged below.
        if (request.textEdit()) {
            FurnidataAuditLog.record(
                    adminId,
                    classname,
                    outcome.created() ? "create" : "edit",
                    oldName != null ? oldName : "",
                    // A text that was not sent kept its value, so the log does not show it cleared.
                    request.name() != null
                            ? FurnitureTextProvider.sanitize(safeName)
                            : (oldName != null ? oldName : ""),
                    oldDesc,
                    FurnitureTextProvider.sanitize(safeDesc));
        }

        // 7. Respond success
        this.client.sendResponse(new FurniEditorResultComposer(true, "Furnidata updated", request.itemId()));
        LOGGER.info(
                "FurniEditorUpdateFurnidataEvent: admin {} updated furnidata for classname '{}' (item {}){}",
                adminId,
                classname,
                request.itemId(),
                outcome.structureWritten() ? " structure " + request.structure().rawValues : "");
    }

    /** The editor permission, and one save per admin per {@link #RATE_LIMIT_MS}. */
    private boolean passesGates(User user) {
        if (!user.hasPermission(Permission.ACC_CATALOGFURNI)) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "No permission"));
            return false;
        }

        int adminId = user.getUserInfo().getId();
        long now = System.currentTimeMillis();
        Long last = LAST_CALL.get(adminId);
        if (last != null && (now - last) < RATE_LIMIT_MS) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Too many requests"));
            return false;
        }
        LAST_CALL.put(adminId, now);
        return true;
    }

    /** Reads the item id and the JSON edit; null once the admin has been told what is wrong with it. */
    private EditRequest readRequest() {
        int itemId = this.packet.readInt();
        JsonObject json;
        try {
            json = JsonParser.parseString(this.packet.readString()).getAsJsonObject();
        } catch (Exception e) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Invalid JSON data"));
            return null;
        }

        if (itemId <= 0) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Invalid item ID"));
            return null;
        }

        String name = json.has("name") ? json.get("name").getAsString() : null;
        String description = json.has("description") ? json.get("description").getAsString() : null;

        // Optional structural block: xdim, ydim, height, canstandon, cansiton,
        // canlayon. Lets the editor push items_base values into the furnidata
        // when the DB is the side that is right. Edit-only: never creates.
        FurnidataStructurePayload structure = FurnidataStructurePayload.parse(json);
        if (!structure.valid()) {
            this.client.sendResponse(new FurniEditorResultComposer(false, structure.error));
            return null;
        }

        EditRequest request = new EditRequest(itemId, name, description, structure);
        if (!request.textEdit() && structure.isEmpty()) {
            this.client.sendResponse(
                    new FurniEditorResultComposer(false, "No name, description or structure provided"));
            return null;
        }
        return request;
    }

    /** A furnidata file the hotel serves itself; a URL source is edited on the web server. */
    private boolean isWritable(FurnitureTextProvider provider) {
        if (provider == null || provider.getSource() == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Furnidata source not configured"));
            return false;
        }
        if (provider.isSourceReadOnly()) {
            this.client.sendResponse(new FurniEditorResultComposer(
                    false, "Furnidata is downloaded from a URL (items.furnidata.path): edit it on the web server"));
            return false;
        }
        return true;
    }

    /**
     * Writes the texts (creating the entry when it is missing) and the structure under the furnidata lock, then
     * tells every client what changed. Null once the admin has been told why nothing was written.
     */
    private WriteOutcome write(
            FurnitureTextProvider provider, String classname, EditRequest request, String safeName, String safeDesc) {
        boolean written;
        boolean created = false;
        boolean structureWritten = false;

        ConfigurationManager config = Emulator.getConfig();
        FurnidataLock.LOCK.lock();
        try {
            FurnidataWriter writer = FurniEditorWriters.forProvider(provider, config);
            written = request.textEdit() && writer.write(classname, request.name(), request.description());
            if (request.textEdit() && !written) {
                // Upsert: no furnidata entry for this classname yet → create a
                // complete one seeded from items_base (id = sprite id).
                Boolean createdNow = this.createEntry(writer, config, classname, request, safeName, safeDesc);
                if (createdNow == null) return null;
                created = createdNow;
            }

            if (!request.structure().isEmpty()) {
                structureWritten = writer.writeStructure(classname, request.structure().rawValues);
                if (!structureWritten && !request.textEdit()) {
                    this.client.sendResponse(new FurniEditorResultComposer(
                            false, "No furnidata entry carries those fields, or nothing changed"));
                    return null;
                }
            }

            broadcastReload(config, provider.reindexFromSource(), structureWritten);
        } catch (FurnidataWriter.MassRemovalException e) {
            LOGGER.error(
                    "FurniEditorUpdateFurnidataEvent: refused furnidata write for '{}': {}", classname, e.getMessage());
            this.client.sendResponse(new FurniEditorResultComposer(false, e.getMessage()));
            return null;
        } catch (IOException e) {
            LOGGER.error("FurniEditorUpdateFurnidataEvent: furnidata write for '{}' failed", classname, e);
            this.client.sendResponse(new FurniEditorResultComposer(false, "Write failed"));
            return null;
        } finally {
            FurnidataLock.LOCK.unlock();
        }
        return new WriteOutcome(created, structureWritten);
    }

    /** Creates the missing entry; true when created, false when it was there after all, null when refused. */
    private Boolean createEntry(
            FurnidataWriter writer,
            ConfigurationManager config,
            String classname,
            EditRequest request,
            String safeName,
            String safeDesc)
            throws IOException {
        Item item = Emulator.getGameEnvironment().getItemManager().getItem(request.itemId());
        if (item == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Item not found"));
            return null;
        }
        String createTier = config.getValue("items.furnidata.create_tier", "custom");
        String entry = FurnidataEntryBuilder.build(
                item, FurnitureTextProvider.sanitize(safeName), FurnitureTextProvider.sanitize(safeDesc));
        FurnidataWriter.CreateResult cr =
                writer.create(item.getName(), item.getSpriteId(), item.getType(), entry, createTier);
        switch (cr) {
            case CREATED:
                return true;
            case ALREADY_EXISTS:
                // entry already present (race / no-op edit) — apply the edit and treat as success
                writer.write(classname, request.name(), request.description());
                return false;
            case ID_COLLISION:
                this.client.sendResponse(
                        new FurniEditorResultComposer(false, "Sprite id already used by another classname"));
                return null;
            default:
                this.client.sendResponse(new FurniEditorResultComposer(false, "Failed to create furnidata entry"));
                return null;
        }
    }

    /**
     * Names travel as a delta. Structural fields do not: clients only pick them up by reloading the furnidata, so
     * hint that instead; a delta over the configured cap is a reload hint too.
     */
    private static void broadcastReload(
            ConfigurationManager config, List<FurnidataEntry> delta, boolean structureWritten) {
        if (structureWritten) {
            broadcastToAll(new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_RELOAD_HINT, List.of()));
        } else if (!delta.isEmpty()) {
            int deltaCap = Integer.parseInt(config.getValue("items.furnidata.delta.cap", "500"));
            FurnitureDataReloadComposer composer = (delta.size() > deltaCap)
                    ? new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_RELOAD_HINT, List.of())
                    : new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_DELTA, delta);
            broadcastToAll(composer);
        }
    }

    /**
     * Auto-mirror the new display name into items_base.public_name (DB) so the
     * server-side fallback (Item.getFullName) and the editor's read-only
     * "Public Name" field stay in sync with the furnidata edit. Only when a
     * name was actually supplied (description-only edits must not blank it).
     * Kept outside FurnidataLock (independent DB write, like the audit log).
     */
    private static void mirrorPublicName(int itemId, String safeName) {
        try {
            new FurniEditorRepository(Emulator.getDatabase().getDataSource())
                    .updatePublicName(itemId, FurnitureTextProvider.sanitize(safeName));
            // Refresh the in-memory Item cache (Item.fullName) in place — no restart needed.
            Emulator.getGameEnvironment().getItemManager().loadItems();
        } catch (Exception e) {
            LOGGER.warn("Failed to mirror furnidata name into items_base.public_name for item {}", itemId, e);
        }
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
