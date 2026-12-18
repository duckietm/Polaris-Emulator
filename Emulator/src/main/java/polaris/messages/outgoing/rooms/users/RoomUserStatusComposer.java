package polaris.messages.outgoing.rooms.users;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import polaris.hotel.guilds.invitations.RoomGroupRoles;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredMoveCarryHelper;
import polaris.hotel.wired.core.WiredUserMovementHelper;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class RoomUserStatusComposer extends MessageComposer {
    private Collection<User> users;
    private Collection<RoomUnit> roomUnits;
    private double overrideZ = -1;
    private boolean withGroupRoles;

    public RoomUserStatusComposer(RoomUnit roomUnit) {
        this.roomUnits = Collections.singletonList(roomUnit);
    }

    public RoomUserStatusComposer(RoomUnit roomUnit, double overrideZ) {
        this(roomUnit);
        this.overrideZ = overrideZ;
    }

    public RoomUserStatusComposer(Collection<RoomUnit> roomUnits, boolean value) {
        this.roomUnits = roomUnits;
    }

    public RoomUserStatusComposer(Collection<User> users) {
        this.users = users;
    }

    /**
     * The status of the user followed by their room group role (see {@link RoomGroupRoles}), sent when that role
     * changes while they are in the room: AIR reads the role from every status record, Polaris only adds it here.
     */
    public static RoomUserStatusComposer withGroupRoles(User user) {
        RoomUserStatusComposer composer = new RoomUserStatusComposer(List.of(user));
        composer.withGroupRoles = true;
        return composer;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.RoomUserStatusComposer);
        if (this.roomUnits != null) {
            List<RoomUnit> roomUnits = new ArrayList<>();

            for (RoomUnit roomUnit : this.roomUnits) {
                if (roomUnit == null
                        || WiredMoveCarryHelper.shouldSuppressStatusComposer(roomUnit)
                        || WiredUserMovementHelper.shouldSuppressStatusComposer(roomUnit)) {
                    continue;
                }

                roomUnits.add(roomUnit);
            }

            this.response.appendInt(roomUnits.size());
            for (RoomUnit roomUnit : roomUnits) {
                this.response.appendInt(roomUnit.getId());
                this.response.appendInt(roomUnit.getPreviousLocation().x);
                this.response.appendInt(roomUnit.getPreviousLocation().y);
                this.response.appendString(
                        (this.overrideZ != -1 ? this.overrideZ : roomUnit.getPreviousLocationZ()) + "");

                this.response.appendInt(roomUnit.getHeadRotation().getValue());
                this.response.appendInt(roomUnit.getBodyRotation().getValue());

                StringBuilder status = new StringBuilder("/");
                for (Map.Entry<RoomUnitStatus, String> entry :
                        roomUnit.getStatusMap().entrySet()) {
                    status.append(entry.getKey())
                            .append(" ")
                            .append(entry.getValue())
                            .append("/");
                }

                this.response.appendString(status.toString());
                roomUnit.setPreviousLocation(roomUnit.getCurrentLocation());
            }
        } else {
            synchronized (this.users) {
                List<User> users = new ArrayList<>();

                for (User user : this.users) {
                    if (user == null
                            || user.getRoomUnit() == null
                            || WiredMoveCarryHelper.shouldSuppressStatusComposer(user.getRoomUnit())
                            || WiredUserMovementHelper.shouldSuppressStatusComposer(user.getRoomUnit())) {
                        continue;
                    }

                    users.add(user);
                }

                this.response.appendInt(users.size());
                for (User user : users) {
                    this.response.appendInt(user.getRoomUnit().getId());
                    this.response.appendInt(user.getRoomUnit().getPreviousLocation().x);
                    this.response.appendInt(user.getRoomUnit().getPreviousLocation().y);
                    this.response.appendString(user.getRoomUnit().getPreviousLocationZ() + "");

                    this.response.appendInt(user.getRoomUnit().getHeadRotation().getValue());
                    this.response.appendInt(user.getRoomUnit().getBodyRotation().getValue());

                    StringBuilder status = new StringBuilder("/");

                    for (Map.Entry<RoomUnitStatus, String> entry :
                            user.getRoomUnit().getStatusMap().entrySet()) {
                        status.append(entry.getKey())
                                .append(" ")
                                .append(entry.getValue())
                                .append("/");
                    }
                    this.response.appendString(status.toString());
                    user.getRoomUnit().setPreviousLocation(user.getRoomUnit().getCurrentLocation());
                }
                if (this.withGroupRoles) this.appendGroupRoles(users);
            }
        }
        return this.response;
    }

    /**
     * After the records, read by the client only while bytes remain: a count, then per user its room unit id and
     * role, the same block as after the room users.
     */
    private void appendGroupRoles(List<User> users) {
        int[] roles = RoomGroupRoles.of(users);
        this.response.appendInt(users.size());
        for (int index = 0; index < users.size(); index++) {
            this.response.appendInt(users.get(index).getRoomUnit().getId());
            this.response.appendInt(roles[index]);
        }
    }

    public Collection<User> getUsers() {
        return users;
    }

    public Collection<RoomUnit> getRoomUnits() {
        return roomUnits;
    }

    public double getOverrideZ() {
        return overrideZ;
    }
}
