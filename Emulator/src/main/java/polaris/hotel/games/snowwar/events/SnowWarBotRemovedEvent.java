package polaris.hotel.games.snowwar.events;

import polaris.messages.ServerMessage;

/** A knocked-out bot is taken off the arena. */
public class SnowWarBotRemovedEvent extends SnowWarGameEvent {
    private final int objectId;

    public SnowWarBotRemovedEvent(int objectId) {
        super(TYPE_PVE_BOT_REMOVED);
        this.objectId = objectId;
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.objectId);
    }
}
