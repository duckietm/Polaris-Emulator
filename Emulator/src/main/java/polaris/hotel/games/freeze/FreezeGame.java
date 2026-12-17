package polaris.hotel.games.freeze;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.games.Game;
import polaris.hotel.games.GamePlayer;
import polaris.hotel.games.GameState;
import polaris.hotel.games.GameTeam;
import polaris.hotel.games.GameTeamColors;
import polaris.hotel.items.interactions.games.freeze.InteractionFreezeBlock;
import polaris.hotel.items.interactions.games.freeze.InteractionFreezeExitTile;
import polaris.hotel.items.interactions.games.freeze.InteractionFreezeTile;
import polaris.hotel.items.interactions.games.freeze.gates.InteractionFreezeGate;
import polaris.hotel.items.interactions.games.freeze.scoreboards.InteractionFreezeScoreboard;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUserAction;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.users.RoomUserActionComposer;
import polaris.plugin.EventHandler;
import polaris.plugin.events.emulator.EmulatorConfigUpdatedEvent;
import polaris.threading.runnables.freeze.FreezeClearEffects;
import polaris.threading.runnables.freeze.FreezeThrowSnowball;

public class FreezeGame extends Game {
    private static final Logger LOGGER = LoggerFactory.getLogger(FreezeGame.class);

    public static final int effectId = 39;

    public static int POWER_UP_POINTS;
    public static int POWER_UP_CHANCE;
    public static int POWER_UP_PROTECT_TIME;
    public static int DESTROY_BLOCK_POINTS;
    public static int FREEZE_TIME;
    public static int FREEZE_LOOSE_SNOWBALL;
    public static int FREEZE_LOOSE_BOOST;
    public static int MAX_LIVES;
    public static int MAX_SNOWBALLS;
    public static int FREEZE_LOOSE_POINTS;
    public static boolean POWERUP_STACK;

    public FreezeGame(Room room) {
        super(FreezeGameTeam.class, FreezeGamePlayer.class, room, true);
        room.setAllowEffects(true);
    }

    @EventHandler
    public static void onConfigurationUpdated(EmulatorConfigUpdatedEvent event) {
        POWER_UP_POINTS = Emulator.getConfig().getInt("hotel.freeze.points.effect");
        POWER_UP_CHANCE = Emulator.getConfig().getInt("hotel.freeze.powerup.chance");
        POWER_UP_PROTECT_TIME = Emulator.getConfig().getInt("hotel.freeze.powerup.protection.time");
        DESTROY_BLOCK_POINTS = Emulator.getConfig().getInt("hotel.freeze.points.block");
        FREEZE_TIME = Emulator.getConfig().getInt("hotel.freeze.onfreeze.time.frozen");
        FREEZE_LOOSE_SNOWBALL = Emulator.getConfig().getInt("hotel.freeze.onfreeze.loose.snowballs");
        FREEZE_LOOSE_BOOST = Emulator.getConfig().getInt("hotel.freeze.onfreeze.loose.explosionboost");
        MAX_LIVES = Emulator.getConfig().getInt("hotel.freeze.powerup.max.lives");
        MAX_SNOWBALLS = Emulator.getConfig().getInt("hotel.freeze.powerup.max.snowballs");
        FREEZE_LOOSE_POINTS = Emulator.getConfig().getInt("hotel.freeze.points.freeze");
        POWERUP_STACK = Emulator.getConfig().getBoolean("hotel.freeze.powerup.protection.stack");
    }

    @Override
    public synchronized void initialise() {
        if (this.state == GameState.RUNNING) return;

        this.resetMap();

        for (GameTeam t : this.teams.values()) {
            t.initialise();
        }

        this.start();
    }

    synchronized void resetMap() {
        for (UserItem item : this.room.getFloorItems()) {
            if (item instanceof InteractionFreezeBlock || item instanceof InteractionFreezeScoreboard) {
                item.setExtradata("0");
                this.room.updateItemState(item);
            }
        }
    }

    public void throwBall(User user, InteractionFreezeTile item) {
        if (!this.state.equals(GameState.RUNNING)
                || !user.getUserInfo().isInGame()
                || user.getUserInfo().getCurrentGame() != this.getClass()) return;

        if (!item.getExtradata().equalsIgnoreCase("0") && !item.getExtradata().isEmpty()) return;

        if (RoomLayout.tilesAdjecent(
                user.getRoomUnit().getCurrentLocation(), this.room.getLayout().getTile(item.getX(), item.getY()))) {
            if (((FreezeGamePlayer) user.getUserInfo().getGamePlayer()).canThrowSnowball()) {
                Emulator.getThreading().run(new FreezeThrowSnowball(user, item, this.room));
            }
        }
    }

    public Set<RoomTile> affectedTilesByExplosion(short x, short y, int radius) {
        Set<RoomTile> tiles = new HashSet<>();

        RoomTile t = this.room.getLayout().getTile(x, y);

        tiles.add(t);
        for (int rotatation = 0; rotatation < 8; rotatation += 2) {
            for (int j = 0; j < radius; j++) {
                t = this.room.getLayout().getTileInFront(this.room.getLayout().getTile(x, y), rotatation, j);

                if (t == null
                        || t.x < 0
                        || t.y < 0
                        || t.x >= this.room.getLayout().getMapSizeX()
                        || t.y >= this.room.getLayout().getMapSizeY()) continue;

                tiles.add(t);
            }
        }

        return tiles;
    }

    public Set<RoomTile> affectedTilesByExplosionDiagonal(short x, short y, int radius) {
        Set<RoomTile> tiles = new HashSet<>();

        for (int rotation = 1; rotation < 9; rotation += 2) {
            RoomTile t = this.room.getLayout().getTile(x, y);

            for (int j = 0; j < radius; j++) {
                t = this.room.getLayout().getTileInFront(this.room.getLayout().getTile(x, y), rotation, j);

                if (t != null) {
                    if (t.x < 0
                            || t.y < 0
                            || t.x >= this.room.getLayout().getMapSizeX()
                            || t.y >= this.room.getLayout().getMapSizeY()) continue;

                    tiles.add(t);
                }
            }
        }

        return tiles;
    }

    public synchronized void explodeBox(InteractionFreezeBlock block, int delay) {
        int powerUp = 0;
        if (Emulator.getRandom().nextInt(100) + 1 <= FreezeGame.POWER_UP_CHANCE) {
            powerUp += Emulator.getRandom().nextInt(6) + 1;
        }

        block.setExtradata(explodedBlockState(powerUp, delay));

        this.room.updateItemState(block);
    }

    /**
     * The state of an exploded block: the power-up (1 for none) and the explosion delay in three digits. The delay was
     * padded with spaces, so a block hit at the centre of the blast (delay 0) read "4  0" and its power-up could never
     * be picked up.
     */
    static String explodedBlockState(int powerUp, int delay) {
        return (powerUp + 1) + String.format("%03d", delay);
    }

    public synchronized void givePowerUp(FreezeGamePlayer player, int powerUpId) {
        player.addScore(FreezeGame.POWER_UP_POINTS);

        switch (powerUpId) {
            case 2: {
                player.increaseExplosion();
                break;
            }

            case 3: {
                player.addSnowball();
                break;
            }

            case 4: {
                // The diagonal power-up throws an X. nextHorizontal starts true, so it used to add the + blast
                // as well, the same as the mega power-up (5).
                player.nextHorizontal = false;
                player.nextDiagonal = true;
                break;
            }

            case 5: {
                player.nextHorizontal = true;
                player.nextDiagonal = true;
                player.tempMassiveExplosion = true;
                break;
            }

            case 6: {
                player.addLife();
                break;
            }

            case 7: {
                player.addProtection();
                break;
            }
        }
    }

    /** The effect of a user who is leaving the field. */
    static final int LEAVING_EFFECT = 4;
    /** A leaving user is moved to an exit four room ticks later, and the effect ends three ticks after that. */
    static final int LEAVE_DELAY_MS = 2000;

    static final int LEAVE_EFFECT_END_MS = 1500;

    /**
     * Takes a player out of the game: they lose the freeze points once more and their team, get the leaving effect,
     * and are moved to an exit a moment later. Called when the freeze that took the last life has ended.
     */
    public synchronized void playerDies(GamePlayer player) {
        if (player instanceof FreezeGamePlayer freezePlayer) {
            freezePlayer.dead = true;
        }

        player.addScore(-FREEZE_LOOSE_POINTS);

        User user = player.getUser();
        // Leaving a running game keeps the knocked-out player's points with the team (Game.removeUser).
        this.removeUser(user);
        this.sendOffTheField(user);
    }

    /** Gives the leaving effect now, moves the user to an exit after the delay, and ends the effect after that. */
    private void sendOffTheField(User user) {
        this.room.giveEffect(user, LEAVING_EFFECT, -1);
        Emulator.getThreading().run(() -> this.moveToExit(user), LEAVE_DELAY_MS);
    }

    private void moveToExit(User user) {
        if (user.getRoomUnit() != null && user.getUserInfo().getCurrentRoom() == this.room) {
            user.getRoomUnit().setCanWalk(true);

            if (this.room.getRoomSpecialTypes().hasFreezeExitTile()) {
                InteractionFreezeExitTile tile = this.room.getRoomSpecialTypes().getRandomFreezeExitTile();
                tile.setExtradata("1");
                this.room.updateItemState(tile);
                this.room.teleportUserToItem(user, tile);
            }
        }

        Emulator.getThreading().run(new FreezeClearEffects(user), LEAVE_EFFECT_END_MS);
    }

    @Override
    public void start() {
        if (this.state != GameState.IDLE) {
            return;
        }

        super.start();

        if (this.room.getRoomSpecialTypes().hasFreezeExitTile()) {
            for (User user : this.room.getUsers()) {
                if (this.getTeamForUser(user) == null) {
                    for (UserItem item : this.room.getItemsAt(user.getRoomUnit().getCurrentLocation())) {
                        // A user without a team on the field leaves it as a player who is out does: with the
                        // leaving effect, to an exit a moment later.
                        if (item instanceof InteractionFreezeTile) {
                            this.sendOffTheField(user);
                            break;
                        }
                    }
                }
            }
        }

        this.refreshGates();

        this.setFreezeTileState("1");
        this.run();
    }

    @Override
    public synchronized void run() {
        try {
            if (this.state.equals(GameState.IDLE)) return;

            this.scheduleTick(1000);

            if (this.state.equals(GameState.PAUSED)) return;

            // Players whose last freeze ended this tick leave after the loop: leaving changes the team's members.
            List<FreezeGamePlayer> out = new ArrayList<>();

            for (GameTeam team : this.teams.values()) {
                for (GamePlayer player : team.getMembers()) {
                    ((FreezeGamePlayer) player).cycle();

                    if (((FreezeGamePlayer) player).isOut()) {
                        out.add((FreezeGamePlayer) player);
                    }
                }

                int totalScore = team.getTotalScore();

                Map<Integer, InteractionFreezeScoreboard> scoreBoards =
                        this.room.getRoomSpecialTypes().getFreezeScoreboards(team.teamColor);

                for (InteractionFreezeScoreboard scoreboard : scoreBoards.values()) {
                    if (scoreboard.getExtradata().isEmpty()) {
                        scoreboard.setExtradata("0");
                    }

                    int oldScore = Integer.parseInt(scoreboard.getExtradata());

                    if (oldScore == totalScore) continue;

                    scoreboard.setExtradata(totalScore + "");
                    this.room.updateItemState(scoreboard);
                }
            }

            for (FreezeGamePlayer player : out) {
                this.playerDies(player);
            }
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }
    }

    @Override
    public void stop() {
        super.stop();

        Set<GameTeam> winningTeams = winningTeams(this.teams.values());

        for (GameTeam team : this.teams.values()) {
            Set<GamePlayer> players = new HashSet<>();

            players.addAll(team.getMembers());

            for (GamePlayer p : players) {
                // Nobody stays frozen once the game is over: the ticks that end a freeze have stopped.
                if (p.getUser() != null && p.getUser().getRoomUnit() != null) {
                    p.getUser().getRoomUnit().setCanWalk(true);
                }

                if (p.getScoreAchievementValue() > 0) {
                    if (winningTeams.contains(team)) {
                        AchievementManager.progressAchievement(
                                p.getUser(),
                                Emulator.getGameEnvironment()
                                        .getAchievementManager()
                                        .getAchievement("FreezeWinner"),
                                p.getScoreAchievementValue());
                        this.room.sendComposer(
                                new RoomUserActionComposer(p.getUser().getRoomUnit(), RoomUserAction.WAVE).compose());
                    }

                    AchievementManager.progressAchievement(
                            p.getUser(),
                            Emulator.getGameEnvironment()
                                    .getAchievementManager()
                                    .getAchievement("FreezePlayer"));
                }
            }
        }

        Map<GameTeamColors, Integer> teamMemberCount = new HashMap<>();
        for (Map.Entry<GameTeamColors, GameTeam> teamEntry : this.teams.entrySet()) {
            teamMemberCount.put(
                    teamEntry.getKey(), teamEntry.getValue().getMembers().size());
        }

        for (Map.Entry<Integer, InteractionFreezeGate> set :
                this.room.getRoomSpecialTypes().getFreezeGates().entrySet()) {
            if (teamMemberCount.containsKey(set.getValue().teamColor)) {
                int amount = Math.min(teamMemberCount.get(set.getValue().teamColor), 5);
                set.getValue().setExtradata(amount + "");
                teamMemberCount.put(set.getValue().teamColor, teamMemberCount.get(set.getValue().teamColor) - amount);
                this.room.updateItemState(set.getValue());
            }
        }

        this.refreshGates();

        this.setFreezeTileState("0");
    }

    public void setFreezeTileState(String state) {
        for (InteractionFreezeExitTile object :
                this.room.getRoomSpecialTypes().getFreezeExitTiles().values()) {
            object.setExtradata(state);
            this.room.updateItemState(object);
        }
    }

    private void refreshGates() {
        Set<RoomTile> tilesToUpdate = new HashSet<>();
        for (UserItem item : this.room.getRoomSpecialTypes().getFreezeGates().values()) {
            tilesToUpdate.add(this.room.getLayout().getTile(item.getX(), item.getY()));
        }

        this.room.updateTiles(tilesToUpdate);
    }
}
