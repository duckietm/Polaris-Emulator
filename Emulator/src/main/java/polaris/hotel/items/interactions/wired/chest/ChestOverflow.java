package polaris.hotel.items.interactions.wired.chest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.earnings.WiredEarnings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;

/**
 * What a contract paid into chests past their capacity. As in Habbo ({@code wiredchests.capacity_info.rule_1} and
 * {@code rule_2}) a wired payment never fails on a full chest: the payment is made whole, and what the chest cannot
 * keep goes on to the chest's owner, furni into their inventory and credits into the "Wired chests" row of their
 * earnings window. It moves only once the whole exchange went through, so a refused one hands everything back.
 */
final class ChestOverflow {
    /** The owner's notification ({@code notification.wired_chests.earnings.*}). */
    static final String NOTIFICATION = "wired_chests.earnings";

    private final Map<InteractionWiredChest, List<Integer>> furni = new LinkedHashMap<>();
    private final Map<InteractionWiredChest, Integer> coins = new LinkedHashMap<>();

    /** Furni the chest took although it was full. */
    void furni(InteractionWiredChest chest, List<Integer> itemIds) {
        this.furni.computeIfAbsent(chest, _ -> new ArrayList<>()).addAll(itemIds);
    }

    /** Coins the chest took although it was full. */
    void coins(InteractionWiredChest chest, int amount) {
        this.coins.merge(chest, amount, Integer::sum);
    }

    /** Passes on what is still past each chest's capacity; what cannot be paid out stays in the chest. */
    void settle(Room room) {
        Set<Integer> owners = new HashSet<>();
        this.furni.forEach((chest, ids) -> {
            if (passFurni(room, chest, ids)) owners.add(chest.getUserId());
        });
        this.coins.forEach((chest, amount) -> {
            if (passCoins(room, chest, amount)) owners.add(chest.getUserId());
        });
        for (int ownerId : owners) {
            User owner = online(ownerId);
            if (owner == null || owner.getClient() == null) continue;
            owner.getClient().sendResponse(new BubbleAlertComposer(NOTIFICATION, Map.of("display", "BUBBLE")));
        }
    }

    private static boolean passFurni(Room room, InteractionWiredChest chest, List<Integer> ids) {
        Map<ChestFurniStoredItem, Integer> moved = chest.withdrawFurni(chest.getUserId(), storage -> {
            int past = Math.min(ids.size(), storage.furniItemCount() - storage.getCapacity());
            return past <= 0
                    ? List.of()
                    : storage.removeFurniByInventoryIds(ids.subList(ids.size() - past, ids.size()));
        });
        if (moved.isEmpty()) return false;
        List<ChestFurniStoredItem> rows = new ArrayList<>(moved.keySet());
        ChestWithdrawals.deliver(online(chest.getUserId()), moved.values());
        logged(room, chest, rows.size(), rows);
        return true;
    }

    private static boolean passCoins(Room room, InteractionWiredChest chest, int amount) {
        ChestStorage storage = chest.getContents();
        int past = Math.min(amount, storage.getCoins() - storage.getCapacity());
        int taken = past <= 0 ? 0 : chest.takeCoins(past);
        if (taken <= 0) return false;
        int ownerId = chest.getUserId();
        if (!WiredEarnings.get().payChestOwner(ownerId, online(ownerId), taken)) {
            chest.returnCoins(taken);
            return false;
        }
        logged(room, chest, taken, null);
        return true;
    }

    private static void logged(Room room, InteractionWiredChest chest, int amount, List<ChestFurniStoredItem> rows) {
        UserInfo owner = info(chest.getUserId());
        chest.getContents()
                .addLog(new ChestStorage.LogEntry(
                        "withdraw", System.currentTimeMillis(), owner == null ? "" : owner.getUsername(), amount, 0));
        try (ChestTransactionLog.Scope _ = ChestTransactionLog.begin(ChestTransactionLog.METHOD_AUTO_WITHDRAW, "")) {
            ChestTransactionLog.record(
                    room == null ? chest.getRoomId() : room.getId(),
                    chest.getId(),
                    chest.chestKind(),
                    ChestTransactionLog.TYPE_WITHDRAW,
                    ChestTransactionLog.SOURCE_WIRED,
                    owner,
                    rows == null ? ChestStorage.COINS_TYPE : -1,
                    amount,
                    0,
                    rows);
        }
        chest.notifyViewers(
                room,
                rows == null
                        ? List.of()
                        : rows.stream().map(row -> row.inventoryId).toList(),
                List.of());
        chest.persistContents(room);
    }

    private static User online(int userId) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment == null || environment.getUserManager() == null
                ? null
                : environment.getUserManager().getUser(userId);
    }

    private static UserInfo info(int userId) {
        User owner = online(userId);
        if (owner != null) return owner.getUserInfo();
        return WiredPlatform.database() == null ? null : UserManager.getOfflineUserInfo(userId);
    }

    /** Whether coins past the chest's capacity can reach its owner. */
    static boolean canPassCoins(InteractionWiredChest chest) {
        return WiredEarnings.get().canPayChestOwner(online(chest.getUserId()));
    }
}
