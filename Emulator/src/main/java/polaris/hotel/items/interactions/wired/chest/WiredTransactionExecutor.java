package polaris.hotel.items.interactions.wired.chest;

import java.util.List;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;

/**
 * The old instant settlement of wired contract terms (wallet payments, copied furni).
 *
 * <p>Refused under the AIR chest model: contract payments go through the wired trade and rewards
 * come out of chests ({@link WiredTradingManager}, {@link WiredChestPayouts}). Kept for callers
 * compiled against it; {@link #execute} always answers false and changes nothing.
 */
public final class WiredTransactionExecutor {
    private WiredTransactionExecutor() {}

    public static boolean execute(User user, Room room, List<InteractionWiredContract> contracts) {
        return false;
    }
}
