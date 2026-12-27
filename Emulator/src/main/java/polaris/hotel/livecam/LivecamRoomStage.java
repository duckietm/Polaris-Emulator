package polaris.hotel.livecam;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import polaris.hotel.bots.Bot;
import polaris.hotel.items.interactions.InteractionWired;
import polaris.hotel.pets.Pet;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomHideWiredSupport;
import polaris.hotel.rooms.RoomState;
import polaris.hotel.users.DanceType;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.rooms.RoomHeightMapComposer;
import polaris.messages.outgoing.rooms.RoomModelComposer;
import polaris.messages.outgoing.rooms.RoomOpenComposer;
import polaris.messages.outgoing.rooms.RoomPaintComposer;
import polaris.messages.outgoing.rooms.RoomPaneComposer;
import polaris.messages.outgoing.rooms.RoomRelativeMapComposer;
import polaris.messages.outgoing.rooms.RoomScoreComposer;
import polaris.messages.outgoing.rooms.RoomThicknessComposer;
import polaris.messages.outgoing.rooms.items.ConfInvisStateComposer;
import polaris.messages.outgoing.rooms.items.HanditemBlockStateComposer;
import polaris.messages.outgoing.rooms.items.RoomFloorItemsComposer;
import polaris.messages.outgoing.rooms.items.RoomWallItemsComposer;
import polaris.messages.outgoing.rooms.pets.RoomPetComposer;
import polaris.messages.outgoing.rooms.users.RoomUnitIdleComposer;
import polaris.messages.outgoing.rooms.users.RoomUserDanceComposer;
import polaris.messages.outgoing.rooms.users.RoomUserEffectComposer;
import polaris.messages.outgoing.rooms.users.RoomUserHandItemComposer;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;
import polaris.messages.outgoing.rooms.users.RoomUsersComposer;

/**
 * A loaded room on the livecam: what a guest entering it would see, without anything about the viewer itself
 * (no rights, no votes, no room data, no doorbell, no room-owner tools).
 */
final class LivecamRoomStage implements LivecamService.Stage {

    private static final int FLOOR_ITEMS_PER_PACKET = 250;

    private final Room room;

    LivecamRoomStage(Room room) {
        this.room = room;
    }

    /** The livecam rule: never a room with a password; otherwise open to everyone, or a public room. */
    static boolean mayBeShown(RoomState state, boolean publicRoom) {
        if (state == null || state == RoomState.PASSWORD) {
            return false;
        }
        return state == RoomState.OPEN || publicRoom;
    }

    @Override
    public int roomId() {
        return this.room.getId();
    }

    @Override
    public String name() {
        return this.room.getName();
    }

    @Override
    public String ownerName() {
        return this.room.getOwnerName();
    }

    @Override
    public int userCount() {
        return this.visibleUsers().size();
    }

    @Override
    public boolean mayBeShown() {
        return this.room.isLoaded() && mayBeShown(this.room.getState(), this.room.isPublicRoom());
    }

    @Override
    public void keepLoaded() {
        this.room.getCycleManager().resetIdleCycles();
    }

    @Override
    public List<ServerMessage> openPackets() {
        List<ServerMessage> packets = new ArrayList<>();
        add(packets, new RoomOpenComposer());
        add(packets, new RoomModelComposer(this.room));
        if (this.room.getWallPaint() != null && !this.room.getWallPaint().equals("0.0")) {
            add(packets, new RoomPaintComposer("wallpaper", this.room.getWallPaint()));
        }
        if (this.room.getFloorPaint() != null && !this.room.getFloorPaint().equals("0.0")) {
            add(packets, new RoomPaintComposer("floor", this.room.getFloorPaint()));
        }
        add(packets, new RoomPaintComposer("landscape", this.room.getBackgroundPaint()));
        add(packets, new RoomScoreComposer(this.room.getScore(), false));
        return packets;
    }

    @Override
    public List<ServerMessage> contentPackets() {
        List<ServerMessage> packets = new ArrayList<>();
        add(packets, new RoomRelativeMapComposer(this.room));
        add(packets, new RoomHeightMapComposer(this.room));

        List<User> users = this.visibleUsers();
        add(packets, new RoomUsersComposer(users));
        add(packets, new RoomUserStatusComposer(users));

        add(packets, new RoomUsersComposer(this.room.getCurrentBots().values(), true));
        for (Bot bot : this.room.getCurrentBots().values()) {
            if (!bot.getRoomUnit().getDanceType().equals(DanceType.NONE)) {
                add(packets, new RoomUserDanceComposer(bot.getRoomUnit()));
            }
            add(
                    packets,
                    new RoomUserStatusComposer(
                            bot.getRoomUnit(), bot.getRoomUnit().getZ()));
        }

        add(packets, new RoomPaneComposer(this.room, false));
        add(packets, new RoomThicknessComposer(this.room));
        add(packets, new RoomWallItemsComposer(this.room));
        this.addFloorItems(packets);
        add(packets, new ConfInvisStateComposer(this.room));
        add(packets, new HanditemBlockStateComposer(this.room));

        if (!this.room.getCurrentPets().isEmpty()) {
            add(packets, new RoomPetComposer(this.room.getCurrentPets().values()));
            for (Pet pet : this.room.getCurrentPets().values()) {
                add(packets, new RoomUserStatusComposer(pet.getRoomUnit()));
            }
        }

        for (User user : users) {
            if (user.getRoomUnit().getDanceType().getType() > 0) {
                add(packets, new RoomUserDanceComposer(user.getRoomUnit()));
            }
            if (user.getRoomUnit().getHandItem() > 0) {
                add(packets, new RoomUserHandItemComposer(user.getRoomUnit()));
            }
            if (user.getRoomUnit().getEffectId() > 0) {
                add(packets, new RoomUserEffectComposer(user.getRoomUnit()));
            }
            if (user.getRoomUnit().isIdle()) {
                add(packets, new RoomUnitIdleComposer(user.getRoomUnit()));
            }
        }
        return packets;
    }

    private void addFloorItems(List<ServerMessage> packets) {
        boolean hideWired = this.room.isHideWired() || RoomHideWiredSupport.isActive(this.room);
        Set<UserItem> chunk = new HashSet<>();
        for (UserItem item : new HashSet<>(this.room.getFloorItems())) {
            if (hideWired && item instanceof InteractionWired) {
                continue;
            }
            chunk.add(item);
            if (chunk.size() == FLOOR_ITEMS_PER_PACKET) {
                add(packets, new RoomFloorItemsComposer(this.room.getFurniOwnerNames(), chunk));
                chunk = new HashSet<>();
            }
        }
        add(packets, new RoomFloorItemsComposer(this.room.getFurniOwnerNames(), chunk));
    }

    private List<User> visibleUsers() {
        List<User> users = new ArrayList<>();
        for (User user : this.room.getUsers()) {
            if (user != null
                    && user.getRoomUnit() != null
                    && !user.getRoomUnit().isInvisible()) {
                users.add(user);
            }
        }
        return users;
    }

    private static void add(List<ServerMessage> packets, MessageComposer composer) {
        ServerMessage message = composer.compose();
        if (message != null) {
            packets.add(message);
        }
    }
}
