package polaris.hotel.items.interactions.wired.triggers;

import com.google.gson.JsonParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.contract.InteractionWiredContract;
import polaris.hotel.items.interactions.wired.effects.WiredEffectCancelTransaction;
import polaris.hotel.items.interactions.wired.effects.WiredEffectGiveCurrencyFromChest;
import polaris.hotel.items.interactions.wired.effects.WiredEffectGiveFurniFromChest;
import polaris.hotel.items.interactions.wired.effects.WiredEffectInitTransaction;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.messages.ServerMessage;

/**
 * The picks of the two transaction triggers: the contracts whose transactions they answer, or the wired box that ran a
 * transaction without a contract (AIR {@code require_contracts_or_trade_wired}). Without picks a trigger answers every
 * transaction of the room, as every box did before the picks existed.
 */
final class WiredTransactionPicks {
    static final String REQUIRE_CONTRACTS_OR_TRADE_WIRED = "wiredfurni.error.require_contracts_or_trade_wired";

    private WiredTransactionPicks() {}

    /** The picks of a save; one that is neither a contract nor a transaction box refuses it. */
    static List<Integer> read(WiredSettings settings) {
        int[] ids = settings.getFurniIds();
        if (ids == null) return List.of();

        Room room = settings.getRoom();
        Set<Integer> picks = new LinkedHashSet<>();
        for (int id : ids) {
            if (id <= 0) continue;
            UserItem item = room == null ? null : room.getUserItem(id);
            if (item != null && !isTransactionFurni(item)) {
                throw new WiredSaveRefusedException(REQUIRE_CONTRACTS_OR_TRADE_WIRED);
            }
            picks.add(id);
        }
        return List.copyOf(picks);
    }

    private static boolean isTransactionFurni(UserItem item) {
        return item instanceof InteractionWiredContract
                || item instanceof WiredEffectInitTransaction
                || item instanceof WiredEffectGiveCurrencyFromChest
                || item instanceof WiredEffectGiveFurniFromChest
                || item instanceof WiredEffectCancelTransaction;
    }

    /** Whether the transaction {@code event} reports ran on one of {@code picks}. */
    static boolean match(List<Integer> picks, WiredEvent event) {
        return picks.isEmpty()
                || event.getSourceItem()
                        .map(item -> picks.contains(item.getId()))
                        .orElse(false);
    }

    /** The stored form; empty without picks, as the rows from before them. */
    static String toData(List<Integer> picks) {
        return picks.isEmpty() ? "" : WiredManager.getGson().toJson(new Data(picks));
    }

    static List<Integer> fromData(String wiredData) {
        if (wiredData == null || !wiredData.startsWith("{")) return List.of();
        Data data;
        try {
            data = WiredManager.getGson().fromJson(wiredData, Data.class);
        } catch (JsonParseException _) {
            return List.of();
        }
        if (data == null || data.itemIds == null) return List.of();
        return data.itemIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
    }

    /** The two pick fields of the definition: the limit and the picks still in the room. */
    static void write(ServerMessage message, List<Integer> picks, Room room) {
        List<Integer> present = picks.stream()
                .filter(id -> room == null || room.getUserItem(id) != null)
                .toList();
        message.appendInt(WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(present.size());
        for (Integer id : present) message.appendInt(id);
    }

    private static final class Data {
        private List<Integer> itemIds;

        private Data(List<Integer> itemIds) {
            this.itemIds = itemIds;
        }
    }
}
