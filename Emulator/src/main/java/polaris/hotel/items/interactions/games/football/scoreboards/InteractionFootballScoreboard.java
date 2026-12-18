package polaris.hotel.items.interactions.games.football.scoreboards;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.games.InteractionGameScoreboard;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.WiredEffectType;

public class InteractionFootballScoreboard extends InteractionGameScoreboard {
    private int score;

    public InteractionFootballScoreboard(ResultSet set, Item baseItem, GameTeamColors teamColor) throws SQLException {
        super(set, baseItem, teamColor);

        try {
            this.score = Integer.parseInt(this.getExtradata());
        } catch (Exception _) {
            this.score = 0;
        }
    }

    public InteractionFootballScoreboard(
            int id,
            int userId,
            Item item,
            String extradata,
            int limitedStack,
            int limitedSells,
            GameTeamColors teamColor) {
        super(id, userId, item, extradata, limitedStack, limitedSells, teamColor);

        try {
            this.score = Integer.parseInt(extradata);
        } catch (Exception _) {
            this.score = 0;
        }
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        return false;
    }

    @Override
    public boolean isWalkable() {
        return false;
    }

    public int changeScore(int amount) {
        this.score += amount;

        if (this.score > 99) {
            this.score = 0;
        }

        if (this.score < 0) {
            this.score = 99;
        }

        this.setExtradata(this.score + "");
        this.needsUpdate(true);

        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(this.getRoomId());
        if (room != null) {
            room.updateItem(this);
        }

        return this.score;
    }

    public int getScore() {
        return this.score;
    }

    public void setScore(int amount) {
        this.score = amount;

        if (this.score > 99) {
            this.score = 0;
        }

        if (this.score < 0) {
            this.score = 99;
        }

        this.setExtradata(this.score + "");
        this.needsUpdate(true);

        Room room = Emulator.getGameEnvironment().getRoomManager().getRoom(this.getRoomId());
        if (room != null) {
            room.updateItem(this);
        }
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) throws Exception {
        boolean byWired = objects.length >= 2 && objects[1] instanceof WiredEffectType;
        // Any visitor could change or clear the score by clicking the board; wired still may.
        if (client != null && !byWired && !mayChangeScore(client, room)) {
            return;
        }

        if (objects.length >= 1
                && objects[0] instanceof Integer
                && client != null
                && !(objects.length >= 2 && objects[1] instanceof WiredEffectType)) {
            int state = (Integer) objects[0];

            switch (state) {
                case 1:
                    {
                        this.changeScore(1);
                    }
                    break;

                case 2:
                    {
                        this.changeScore(-1);
                    }
                    break;

                default:
                    this.setScore(0);
                    break;
            }
        } else {
            this.changeScore(1);
        }

        // State triggers fire after the rights check and the change, as in InteractionDefault:
        // a click that changed nothing no longer fires them, and conditions see the new state.
        super.onClick(client, room, objects);
    }

    static boolean mayChangeScore(GameClient client, Room room) {
        return client.getUser() != null
                && room != null
                && (room.hasRights(client.getUser()) || client.getUser().hasPermission(Permission.ACC_ANYROOMOWNER));
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOn(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public void onWalkOff(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}
}
