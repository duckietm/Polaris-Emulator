package polaris.messages.incoming.furnieditor;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.FurnidataEntry;
import polaris.hotel.items.FurnidataLock;
import polaris.hotel.items.FurnidataWriter;
import polaris.hotel.items.FurnitureTextProvider;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.furnieditor.FurniEditorResultComposer;
import polaris.messages.outgoing.furniture.FurnitureDataReloadComposer;

/**
 * Incoming handler 10048 — admin reverts ONE furni's furnidata entry.
 *
 * <p>The packet carries only the item id (the editor's "Revert" button on one furni; see the
 * client's {@code FurniEditorRevertFurnidataComposer(itemId)}), so only that classname's
 * entry is reverted: it is set back to its value in the newest backup where it differs, or
 * removed when the editor created it. Every other entry stays as it is. The writer backs the
 * current file up first and refuses writes that would drop many entries.
 *
 * <p>Flow: permission check → read item_id → resolve classname → under FurnidataLock:
 * FurnidataWriter.revertEntry → FurnitureTextProvider.reindexFromSource →
 * broadcast FurnitureDataReloadComposer (10047) → audit log → respond.
 */
public class FurniEditorRevertFurnidataEvent extends MessageHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(FurniEditorRevertFurnidataEvent.class);

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();

        // 1. Permission check
        if (!user.hasPermission(Permission.ACC_CATALOGFURNI)) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "No permission"));
            return;
        }

        // 2. Read packet
        int itemId = this.packet.readInt();

        if (itemId <= 0) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Invalid item ID"));
            return;
        }

        // 3. Resolve classname from item_id (reuse static helper from update handler)
        String classname = FurniEditorUpdateFurnidataEvent.classnameForItem(itemId);
        if (classname == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Item not found"));
            return;
        }

        // 4. Verify provider is configured
        GameEnvironment environment = Emulator.getGameEnvironment();
        FurnitureTextProvider provider = environment.getFurnitureTextProvider();

        if (provider == null || provider.getSource() == null) {
            this.client.sendResponse(new FurniEditorResultComposer(false, "Furnidata source not configured"));
            return;
        }
        if (provider.isSourceReadOnly()) {
            this.client.sendResponse(new FurniEditorResultComposer(
                    false, "Furnidata is downloaded from a URL (items.furnidata.path): edit it on the web server"));
            return;
        }

        int adminId = user.getUserInfo().getId();
        String oldName = provider.getName(classname);
        String newName;

        // 5. Revert this one entry + reindex + broadcast under the shared lock
        FurnidataWriter.RevertResult result;
        List<FurnidataEntry> delta;
        ConfigurationManager config = Emulator.getConfig();

        FurnidataLock.LOCK.lock();
        try {
            FurnidataWriter writer = FurniEditorWriters.forProvider(provider, config);
            Item item = environment.getItemManager().getItem(itemId);
            FurnitureType type = item == null ? null : item.getType();
            result = writer.revertEntry(classname, type, FurnidataAuditLog.createLog());
            if (result == FurnidataWriter.RevertResult.NOT_FOUND) {
                this.client.sendResponse(
                        new FurniEditorResultComposer(false, "No furnidata entry or backup for this furni"));
                return;
            }
            if (result == FurnidataWriter.RevertResult.ID_MISMATCH) {
                this.client.sendResponse(new FurniEditorResultComposer(
                        false, "The backup holds this furni under another id: revert refused"));
                return;
            }
            if (result == FurnidataWriter.RevertResult.NOTHING_TO_REVERT) {
                this.client.sendResponse(
                        new FurniEditorResultComposer(false, "No backup holds an older value for this furni"));
                return;
            }

            delta = provider.reindexFromSource();
            newName = provider.getName(classname);

            if (!delta.isEmpty()) {
                int deltaCap = Integer.parseInt(config.getValue("items.furnidata.delta.cap", "500"));
                FurnitureDataReloadComposer composer = (delta.size() > deltaCap)
                        ? new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_RELOAD_HINT, List.of())
                        : new FurnitureDataReloadComposer(FurnitureDataReloadComposer.MODE_DELTA, delta);
                broadcastToAll(composer);
            }
        } catch (FurnidataWriter.MassRemovalException e) {
            LOGGER.error(
                    "FurniEditorRevertFurnidataEvent: refused revert of '{}' (item {}): {}",
                    classname,
                    itemId,
                    e.getMessage());
            this.client.sendResponse(new FurniEditorResultComposer(false, e.getMessage()));
            return;
        } catch (java.io.IOException e) {
            LOGGER.error("FurniEditorRevertFurnidataEvent: revert of '{}' (item {}) failed", classname, itemId, e);
            this.client.sendResponse(new FurniEditorResultComposer(false, "Write failed"));
            return;
        } finally {
            FurnidataLock.LOCK.unlock();
        }

        // 6. Audit log (outside lock — DB write, not latency-sensitive)
        FurnidataAuditLog.record(
                adminId, classname, "revert", oldName != null ? oldName : "", newName != null ? newName : "", "", "");

        // 7. Respond success
        String message = result == FurnidataWriter.RevertResult.REMOVED
                ? "Furnidata entry removed (it was not in the backup)"
                : "Furnidata reverted";
        this.client.sendResponse(new FurniEditorResultComposer(true, message, itemId));
        LOGGER.info(
                "FurniEditorRevertFurnidataEvent: admin {} reverted furnidata entry '{}' (item {}): {}",
                adminId,
                classname,
                itemId,
                result);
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
