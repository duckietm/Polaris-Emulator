package polaris.threading.runnables.freeze;

import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.games.GameState;
import polaris.hotel.games.freeze.FreezeGame;
import polaris.hotel.games.freeze.FreezeGamePlayer;
import polaris.hotel.items.interactions.games.freeze.InteractionFreezeBlock;
import polaris.hotel.items.interactions.games.freeze.InteractionFreezeTile;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

class FreezeHandleSnowballExplosion implements Runnable {
    private static final Logger LOGGER = LoggerFactory.getLogger(FreezeHandleSnowballExplosion.class);

    /** The exploding animation of a freeze tile; the ring and two unused digits follow it. */
    private static final String EXPLODING_ANIMATION = "11";

    /** A ring of the blast lights up this many milliseconds after the one inside it. */
    private static final int RING_DELAY_MILLIS = 100;

    private final FreezeThrowSnowball thrownData;

    public FreezeHandleSnowballExplosion(FreezeThrowSnowball thrownData) {
        this.thrownData = thrownData;
    }

    /**
     * The extradata a freeze tile carries while the blast passes over it: the exploding animation, the ring the tile
     * sits in, and two digits the client ignores. A ring past the ninth would lengthen the code, which the client
     * reads as a different animation, so it is held at the last one that fits - the blast never reaches that far,
     * since the explosion boost is capped at five.
     */
    static String explodingState(int ring) {
        return EXPLODING_ANIMATION + Math.min(Math.max(ring, 0), 9) + "00";
    }

    @Override
    public void run() {
        try {
            if (this.thrownData == null || this.thrownData.user.getUserInfo().getGamePlayer() == null) return;

            FreezeGamePlayer player =
                    (FreezeGamePlayer) this.thrownData.user.getUserInfo().getGamePlayer();

            if (player == null) return;

            player.addSnowball();

            Set<RoomTile> tiles = new HashSet<>();

            FreezeGame game = ((FreezeGame) this.thrownData.room.getGame(FreezeGame.class));

            if (game == null) return;

            if (player.nextHorizontal) {
                tiles.addAll(game.affectedTilesByExplosion(
                        this.thrownData.targetTile.getX(),
                        this.thrownData.targetTile.getY(),
                        this.thrownData.radius + 1));
            }

            if (player.nextDiagonal) {
                tiles.addAll(game.affectedTilesByExplosionDiagonal(
                        this.thrownData.targetTile.getX(),
                        this.thrownData.targetTile.getY(),
                        this.thrownData.radius + 1));
                player.nextDiagonal = false;
                // The next ball after a diagonal one blasts straight again.
                player.nextHorizontal = true;
            }

            Set<InteractionFreezeTile> freezeTiles = new HashSet<>();

            for (RoomTile roomTile : tiles) {
                Set<UserItem> items = this.thrownData.room.getItemsAt(roomTile);

                // Track if we already processed a block at this tile to prevent stacking exploit
                boolean blockProcessedAtTile = false;

                for (UserItem freezeTile : items) {
                    if (freezeTile instanceof InteractionFreezeTile || freezeTile instanceof InteractionFreezeBlock) {
                        // The blast is four straight arms and, with the diagonal power-up, four diagonal ones, each
                        // one step per ring. On a diagonal arm a step moves one tile in x and one in y, so the ring is
                        // the x offset; on a straight arm only one axis moves, so the ring is the plain distance.
                        int ring;
                        if (freezeTile.getX() != this.thrownData.targetTile.getX()
                                && freezeTile.getY() != this.thrownData.targetTile.getY()) {
                            ring = Math.abs(freezeTile.getX() - this.thrownData.targetTile.getX());
                        } else {
                            ring = (int) Math.ceil(this.thrownData
                                    .room
                                    .getLayout()
                                    .getTile(this.thrownData.targetTile.getX(), this.thrownData.targetTile.getY())
                                    .distance(roomTile));
                        }

                        if (freezeTile instanceof InteractionFreezeTile tile) {
                            freezeTile.setExtradata(explodingState(ring));
                            freezeTiles.add(tile);
                            this.thrownData.room.updateItem(freezeTile);

                            Set<User> users = new HashSet<>();
                            users.addAll(this.thrownData.room.getUsersAt(freezeTile.getX(), freezeTile.getY()));

                            for (User user : users) {
                                if (user.getUserInfo().getGamePlayer() != null
                                        && user.getUserInfo().getGamePlayer() instanceof FreezeGamePlayer) {
                                    FreezeGamePlayer hPlayer = (FreezeGamePlayer)
                                            user.getUserInfo().getGamePlayer();
                                    // A hit counts only while the game runs: a blast still counting down when it ended,
                                    // or the rest of the blast that took the last opponent, takes no life and no
                                    // points.
                                    if (!game.state.equals(GameState.RUNNING) || !hPlayer.canGetFrozen()) continue;

                                    if (hPlayer.getTeamColor().equals(player.getTeamColor()))
                                        player.addScore(-FreezeGame.FREEZE_LOOSE_POINTS);
                                    else player.addScore(FreezeGame.FREEZE_LOOSE_POINTS);

                                    ((FreezeGamePlayer) user.getUserInfo().getGamePlayer()).freeze();

                                    if (this.thrownData.user != user) {
                                        AchievementManager.progressAchievement(
                                                user,
                                                Emulator.getGameEnvironment()
                                                        .getAchievementManager()
                                                        .getAchievement("EsA"));
                                    }
                                }
                            }
                        } else if (freezeTile instanceof InteractionFreezeBlock block) {
                            // Only process ONE block per tile to prevent stacking exploit
                            // Stacking many blocks and exploding them causes massive lag
                            if (!blockProcessedAtTile
                                    && freezeTile.getExtradata().equalsIgnoreCase("0")) {
                                game.explodeBox(block, ring * RING_DELAY_MILLIS);
                                player.addScore(FreezeGame.DESTROY_BLOCK_POINTS);
                                blockProcessedAtTile = true;
                            }
                        }
                    }
                }
            }

            Emulator.getThreading().run(new FreezeResetExplosionTiles(freezeTiles, this.thrownData.room), 1000);
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }
    }
}
