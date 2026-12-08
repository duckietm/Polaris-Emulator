package polaris.hotel.games.snowwar.objects;

import polaris.hotel.games.snowwar.SnowWarConstants;
import polaris.hotel.games.snowwar.SnowWarMath;
import polaris.hotel.games.snowwar.SnowWarPveState;
import polaris.messages.ServerMessage;

/**
 * The snowman the players defend in the cooperative mode. It stands on one
 * tile (in TILE coordinates), blocks walking there and stops snowballs.
 */
public class SnowWarSnowmanObject extends SnowWarGameObject {
    private final int x;
    private final int y;
    private final int direction;
    private final SnowWarPveState state;

    public SnowWarSnowmanObject(int objectId, int x, int y, int direction, SnowWarPveState state) {
        super(objectId);
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.state = state;
    }

    public int getX() {
        return this.x;
    }

    public int getY() {
        return this.y;
    }

    public boolean testCollision(SnowWarSnowballObject ball) {
        return ball.getHeight() < SnowWarConstants.SNOWMAN_COLLISION_HEIGHT
                && SnowWarMath.circlesOverlap(
                        ball.getLocH(),
                        ball.getLocV(),
                        SnowWarConstants.SNOWBALL_RADIUS,
                        SnowWarMath.tileToWorld(this.x),
                        SnowWarMath.tileToWorld(this.y),
                        SnowWarConstants.SNOWMAN_RADIUS);
    }

    @Override
    public int[] getChecksumValues() {
        return new int[] {
            SnowWarConstants.OBJECT_TYPE_SNOWMAN,
            this.objectId,
            SnowWarMath.tileToWorld(this.x),
            SnowWarMath.tileToWorld(this.y),
            this.direction,
            this.state.getMaxHitPoints(),
            this.state.getHitPoints(),
            this.state.getWave(),
            this.state.getTotalWaves(),
            this.state.getEnemiesRemaining(),
            this.state.getOutcome()
        };
    }

    @Override
    public void serialize(ServerMessage response) {
        for (int value : this.getChecksumValues()) {
            response.appendInt(value);
        }
    }

    @Override
    public boolean isAlive() {
        return true;
    }
}
