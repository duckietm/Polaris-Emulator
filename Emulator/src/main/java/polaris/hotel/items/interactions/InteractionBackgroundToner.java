package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.threading.runnables.BackgroundAnimation;

public class InteractionBackgroundToner extends UserItem {
    public InteractionBackgroundToner(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionBackgroundToner(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void serializeExtradata(ServerMessage serverMessage) {
        serverMessage.appendInt(5 + (this.isLimited() ? 256 : 0));
        serverMessage.appendInt(4);
        if (this.getExtradata().split(":").length == 4) {
            String[] colorData = this.getExtradata().split(":");
            serverMessage.appendInt(Integer.valueOf(colorData[0]));
            serverMessage.appendInt(Integer.valueOf(colorData[1]));
            serverMessage.appendInt(Integer.valueOf(colorData[2]));
            serverMessage.appendInt(Integer.valueOf(colorData[3]));
        } else {
            serverMessage.appendInt(0);
            serverMessage.appendInt(126);
            serverMessage.appendInt(126);
            serverMessage.appendInt(126);
            this.setExtradata("0:126:126:126");
            this.needsUpdate(true);
            Emulator.getThreading().run(this);
        }

        super.serializeExtradata(serverMessage);
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        return true;
    }

    @Override
    public boolean isWalkable() {
        return this.getBaseItem().allowWalk();
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        if (client != null) {
            if (!client.getUser().getRoomUnit().getRoom().hasRights(client.getUser())) {
                ScripterManager.scripterDetected(
                        client,
                        Emulator.getTexts()
                                .getValue("scripter.warning.item.bgtoner.permission")
                                .replace(
                                        "%username%",
                                        client.getUser().getUserInfo().getUsername())
                                .replace("%room%", room.getName())
                                .replace("%owner%", room.getOwnerName()));
                return;
            }

            if (client.getUser().getRoomUnit().cmdSit
                    && client.getUser().getRoomUnit().getEffectId() == 1337) {
                new BackgroundAnimation(this, room).run();
                return;
            }
        }

        if (this.getExtradata().split(":").length == 4) {
            String[] data = this.getExtradata().split(":");
            this.setExtradata((data[0].equals("0") ? "1" : "0") + ":" + data[1] + ":" + data[2] + ":" + data[3]);
            room.updateItem(this);
        } else {
            this.setExtradata("0:126:126:126");
            room.updateItem(this);
        }
        this.needsUpdate(true);
        Emulator.getThreading().run(this);

        // State triggers fire after the rights check and the change, as in InteractionDefault:
        // a click that changed nothing no longer fires them, and conditions see the new state.
        super.onClick(client, room, objects);
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOn(roomUnit, room, objects);
    }

    @Override
    public void onWalkOff(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {
        super.onWalkOff(roomUnit, room, objects);
    }

    @Override
    public boolean isUsable() {
        return true;
    }
}
