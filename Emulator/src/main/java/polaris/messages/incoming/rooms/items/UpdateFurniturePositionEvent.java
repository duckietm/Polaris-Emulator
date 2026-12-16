package polaris.messages.incoming.rooms.items;

import java.util.ArrayList;
import java.util.List;
import polaris.hotel.items.FurnitureDirections;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.BuildHeightPolicy;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomPlayTestSupport;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredMoveCarryHelper;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertKeys;
import polaris.messages.outgoing.rooms.WiredMovementsComposer;
import polaris.messages.outgoing.rooms.items.FloorItemUpdateComposer;

public class UpdateFurniturePositionEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 100;
    }

    @Override
    public void handle() throws Exception {
        Room room = currentRoom();
        if (room == null) return;

        int furniId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        if (!RoomItemInputGuard.isPositiveId(furniId)) return;

        UserItem item = room.getUserItem(furniId);
        // A wall furni has no tile to move to: it moves along the wall (MoveWallItemEvent).
        if (item == null || item.getBaseItem() == null || item.getBaseItem().getType() != FurnitureType.FLOOR) return;

        // AIR playtest mode: the user moves and rotates furni as a visitor without rights.
        if (RoomPlayTestSupport.isRestricted(this.client.getUser())) {
            this.client.sendResponse(new BubbleAlertComposer(
                    BubbleAlertKeys.FURNITURE_PLACEMENT_ERROR.key, FurnitureMovementError.NO_RIGHTS.errorCode));
            this.client.sendResponse(new FloorItemUpdateComposer(item));
            return;
        }

        int x = this.packet.readInt();
        int y = this.packet.readInt();
        double z = this.packet.readInt() / 10000.0;
        // A direction the furni's asset does not list is stored as its default one, as in Habbo.
        int rotation = FurnitureDirections.of(item).place(this.packet.readInt());

        RoomTile tile = room.getLayout().getTile((short) x, (short) y);
        if (tile == null) return;

        FurnitureMovementError error = room.canPlaceFurnitureAt(item, this.client.getUser(), tile, rotation);
        if (error != FurnitureMovementError.NONE) {
            this.client.sendResponse(
                    new BubbleAlertComposer(BubbleAlertKeys.FURNITURE_PLACEMENT_ERROR.key, error.errorCode));
            this.client.sendResponse(new FloorItemUpdateComposer(item));
            return;
        }

        RoomTile oldTile = room.getLayout().getTile(item.getX(), item.getY());
        double oldZ = item.getZ();

        // A height of one's own choosing is for whoever may use the build height widget, change wired (the creator
        // tools' @altitude) or own any room; other rights holders move the furni and the room stacks it.
        boolean mayChooseHeight = mayChooseHeight(room, this.client.getUser());

        if (!mayChooseHeight && tile == oldTile && rotation == item.getRotation()) {
            this.client.sendResponse(new FloorItemUpdateComposer(item));
            return;
        }

        // Only the height changes (the creator tools' inspection sets @altitude this way): the furni goes through the
        // wired lift, which takes the users and bots standing or sitting on it along in the same animation. Placed
        // directly, the furni glided to its new height while the units on it stayed where they were.
        if (tile == oldTile && rotation == item.getRotation() && Double.compare(z, oldZ) != 0) {
            error = WiredMoveCarryHelper.moveFurni(
                    room, null, item, tile, rotation, z, this.client.getUser(), false, null);
            if (error != FurnitureMovementError.NONE) {
                this.client.sendResponse(
                        new BubbleAlertComposer(BubbleAlertKeys.FURNITURE_PLACEMENT_ERROR.key, error.errorCode));
                this.client.sendResponse(new FloorItemUpdateComposer(item));
                return;
            }

            room.getRollerManager().noteMovedByUser(item);
            return;
        }

        error = mayChooseHeight
                ? room.moveFurniTo(item, tile, rotation, z, this.client.getUser(), false, true)
                : room.moveFurniTo(item, tile, rotation, this.client.getUser(), false, true);
        if (error != FurnitureMovementError.NONE) {
            this.client.sendResponse(
                    new BubbleAlertComposer(BubbleAlertKeys.FURNITURE_PLACEMENT_ERROR.key, error.errorCode));
            this.client.sendResponse(new FloorItemUpdateComposer(item));
            return;
        }

        // Furni a user just put down or moved rests one tick before a roller acts on it.
        room.getRollerManager().noteMovedByUser(item);

        if (oldTile != null) {
            List<WiredMovementsComposer.MovementData> movements = new ArrayList<>(1);
            movements.add(WiredMovementsComposer.furniMovement(
                    item.getId(),
                    oldTile.x,
                    oldTile.y,
                    tile.x,
                    tile.y,
                    oldZ,
                    item.getZ(),
                    item.getRotation(),
                    WiredMovementsComposer.DEFAULT_DURATION));

            room.sendComposer(new WiredMovementsComposer(movements).compose());
        }
    }

    static boolean mayChooseHeight(Room room, User user) {
        return user != null
                && (BuildHeightPolicy.mayUse(user, room.hasRights(user))
                        || room.canModifyWired(user)
                        || user.hasPermission(Permission.ACC_ANYROOMOWNER));
    }
}
