package polaris.hotel.items.interactions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.clothingvalidation.ClothingValidationManager;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.rooms.users.RoomUserDataComposer;
import polaris.messages.outgoing.users.UserDataComposer;

public class InteractionMannequin extends UserItem {
    /** AIR's mannequin clothing: chest accessory, coat, shirt, trousers, shoes and belt. */
    private static final Set<String> CLOTHING_TYPES = Set.of("ca", "cc", "ch", "lg", "sh", "wa");

    /** What belongs to the wearer's head: a mannequin neither keeps nor hands out these. */
    private static final Set<String> HEAD_TYPES = Set.of("hd", "hr", "he", "ea", "ha", "fa");

    public InteractionMannequin(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public InteractionMannequin(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public int getMaximumRotations() {
        return 8;
    }

    @Override
    public void serializeExtradata(ServerMessage serverMessage) {
        serverMessage.appendInt(1 + (this.isLimited() ? 256 : 0));
        serverMessage.appendInt(3);
        if (this.getExtradata().split(":").length >= 2) {
            String[] data = this.getExtradata().split(":");
            serverMessage.appendString("GENDER");
            serverMessage.appendString(data[0].toLowerCase());
            serverMessage.appendString("FIGURE");
            serverMessage.appendString(data[1]);
            serverMessage.appendString("OUTFIT_NAME");
            serverMessage.appendString((data.length >= 3 ? data[2] : ""));
        } else {
            serverMessage.appendString("GENDER");
            serverMessage.appendString("m");
            serverMessage.appendString("FIGURE");
            serverMessage.appendString("");
            serverMessage.appendString("OUTFIT_NAME");
            serverMessage.appendString("My Look");
            this.setExtradata("m: :My look");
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
        return false;
    }

    /** The clothes of a look, without the parts of the head. */
    public static String clothesOf(String look) {
        StringBuilder clothes = new StringBuilder();
        for (String part : look.split("\\.")) {
            if (part.isBlank() || HEAD_TYPES.contains(part.split("-", 2)[0])) continue;
            if (!clothes.isEmpty()) clothes.append('.');
            clothes.append(part);
        }
        return clothes.toString();
    }

    /**
     * The player's look dressed in the mannequin's clothes: every clothing part of the player goes and the mannequin's
     * take their place (AIR), so the result is the one the window previews. Head, hair and what is worn on them are
     * never taken from the mannequin. Appending the parts without replacing them used to add another shoe, belt, jacket... on every click,
     * until the look outgrew what may be saved. Null when the mannequin wears nothing.
     */
    static String mannequinLook(String playerLook, String mannequinFigure) {
        Map<String, String> worn = new LinkedHashMap<>();
        for (String part : mannequinFigure.split("\\.")) {
            String type = part.split("-", 2)[0];
            if (part.isBlank() || HEAD_TYPES.contains(type)) continue;
            worn.put(type, part);
        }

        if (worn.isEmpty()) return null;

        StringBuilder look = new StringBuilder();
        for (String part : playerLook.split("\\.")) {
            String type = part.split("-", 2)[0];
            if (part.isEmpty() || CLOTHING_TYPES.contains(type) || worn.containsKey(type)) continue;
            look.append(part).append('.');
        }

        return look.append(String.join(".", worn.values())).toString();
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        String[] data = this.getExtradata().split(":");

        if (data.length < 2) return;

        String gender = data[0];
        String figure = data[1];

        if (gender.isEmpty()
                || figure.isEmpty()
                || (!gender.equalsIgnoreCase("m") && !gender.equalsIgnoreCase("f"))
                || !client.getUser().getUserInfo().getGender().name().equalsIgnoreCase(gender)) return;

        String newLook = mannequinLook(client.getUser().getUserInfo().getLook(), figure);

        if (newLook == null) return;

        if (newLook.length() > 512) return;

        client.getUser()
                .getUserInfo()
                .setLook(
                        ClothingValidationManager.VALIDATE_ON_MANNEQUIN
                                ? ClothingValidationManager.validateLook(
                                        client.getUser(),
                                        newLook,
                                        client.getUser()
                                                .getUserInfo()
                                                .getGender()
                                                .name())
                                : newLook);
        room.sendComposer(new RoomUserDataComposer(client.getUser()).compose());
        client.sendResponse(new UserDataComposer(client.getUser()));
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOff(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}
}
