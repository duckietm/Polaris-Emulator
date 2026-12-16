package polaris.threading.runnables;

import java.util.Set;
import java.util.function.BooleanSupplier;
import polaris.Emulator;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.interactions.games.battlebanzai.InteractionBattleBanzaiSphere;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.items.ItemsDataUpdateComposer;

public class BattleBanzaiTilesFlicker implements Runnable {
    private final Set<UserItem> items;
    private final GameTeamColors color;
    private final Room room;

    private boolean on = false;
    private int count = 0;

    private final BooleanSupplier stillCurrent;

    public BattleBanzaiTilesFlicker(Set<UserItem> items, GameTeamColors color, Room room) {
        this(items, color, room, () -> true);
    }

    /**
     * {@code stillCurrent} says whether the game that ended is still the last one: a game started again during the
     * five seconds of flicker had its fresh tiles overwritten, the last run leaving the old winner's tiles locked.
     */
    public BattleBanzaiTilesFlicker(
            Set<UserItem> items, GameTeamColors color, Room room, BooleanSupplier stillCurrent) {
        this.items = items;
        this.color = color;
        this.room = room;
        this.stillCurrent = stillCurrent == null ? () -> true : stillCurrent;
    }

    @Override
    public void run() {
        if (this.items == null || this.room == null) return;
        if (!this.stillCurrent.getAsBoolean()) return;

        int state = 0;
        if (this.on) {
            state = (this.color.type * 3) + 2;
            this.on = false;
        } else {
            this.on = true;
        }

        for (UserItem item : this.items) {
            item.setExtradata(state + "");
        }

        this.room.sendComposer(new ItemsDataUpdateComposer(this.items).compose());

        if (this.count == 9) {
            for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(InteractionBattleBanzaiSphere.class)) {
                item.setExtradata("0");
                this.room.updateItemState(item);
            }
            return;
        }

        this.count++;

        Emulator.getThreading().run(this, 500);
    }
}
