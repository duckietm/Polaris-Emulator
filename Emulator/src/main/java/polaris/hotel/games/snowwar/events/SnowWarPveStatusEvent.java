package polaris.hotel.games.snowwar.events;

import polaris.hotel.games.snowwar.SnowWarPveState;
import polaris.messages.ServerMessage;

/** The snowman's hit points, the wave and the bots left, sent on every change. */
public class SnowWarPveStatusEvent extends SnowWarGameEvent {
    private final int hitPoints;
    private final int maxHitPoints;
    private final int wave;
    private final int totalWaves;
    private final int enemiesRemaining;
    private final int outcome;

    public SnowWarPveStatusEvent(SnowWarPveState state) {
        super(TYPE_PVE_STATUS);
        this.hitPoints = state.getHitPoints();
        this.maxHitPoints = state.getMaxHitPoints();
        this.wave = state.getWave();
        this.totalWaves = state.getTotalWaves();
        this.enemiesRemaining = state.getEnemiesRemaining();
        this.outcome = state.getOutcome();
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.hitPoints);
        response.appendInt(this.maxHitPoints);
        response.appendInt(this.wave);
        response.appendInt(this.totalWaves);
        response.appendInt(this.enemiesRemaining);
        response.appendInt(this.outcome);
    }
}
