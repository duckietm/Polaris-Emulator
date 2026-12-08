package polaris.hotel.games.snowwar.events;

import polaris.hotel.games.snowwar.SnowWarAttributes;
import polaris.hotel.games.snowwar.SnowWarGamePlayer;
import polaris.messages.ServerMessage;

/** A bot enters the arena mid-match (a wave of the cooperative mode). */
public class SnowWarBotSpawnEvent extends SnowWarGameEvent {
    private final int objectId;
    private final int userId;
    private final int teamId;
    private final int worldX;
    private final int worldY;
    private final int rotation;
    private final int health;
    private final int snowballCount;
    private final String name;
    private final String look;
    private final String gender;

    public SnowWarBotSpawnEvent(SnowWarGamePlayer bot) {
        super(TYPE_PVE_BOT_SPAWN);
        SnowWarAttributes attr = bot.getAttributes();
        this.objectId = bot.getObjectId();
        this.userId = bot.getUserId();
        this.teamId = bot.getTeamId();
        this.worldX = attr.getWorldPosition().getX();
        this.worldY = attr.getWorldPosition().getY();
        this.rotation = attr.getRotation();
        this.health = attr.getHealth().get();
        this.snowballCount = attr.getSnowballCount().get();
        this.name = bot.getName();
        this.look = bot.getLook();
        this.gender = bot.getGender();
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.objectId);
        response.appendInt(this.userId);
        response.appendInt(this.teamId);
        response.appendInt(this.worldX);
        response.appendInt(this.worldY);
        response.appendInt(this.rotation);
        response.appendInt(this.health);
        response.appendInt(this.snowballCount);
        response.appendString(this.name);
        response.appendString(this.look);
        response.appendString(this.gender);
    }
}
