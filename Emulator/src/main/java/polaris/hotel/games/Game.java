package polaris.hotel.games;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.interactions.InteractionWiredHighscore;
import polaris.hotel.items.interactions.games.InteractionGameTimer;
import polaris.hotel.items.interactions.wired.extra.WiredBlob;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.highscores.WiredHighscoreDataEntry;
import polaris.hotel.wired.highscores.WiredHighscoreScoreType;
import polaris.messages.outgoing.guides.GuideSessionPartnerIsPlayingComposer;
import polaris.plugin.Event;
import polaris.plugin.events.games.GameStartedEvent;
import polaris.plugin.events.games.GameStoppedEvent;
import polaris.plugin.events.games.GameUserJoinEvent;
import polaris.plugin.events.games.GameUserLeaveEvent;
import polaris.threading.runnables.SaveScoreForTeam;

public abstract class Game implements Runnable {
    private static final Logger LOGGER = LoggerFactory.getLogger(Game.class);
    // Concurrent: several paths iterate the teams without the lock while players join and leave.
    protected final Map<GameTeamColors, GameTeam> teams = new ConcurrentHashMap<>();
    protected final Room room;
    /** Who was on a team when the round began: only they played it, and each counts it once. */
    private final Set<Integer> roundPlayers = ConcurrentHashMap.newKeySet();

    private final Class<? extends GameTeam> gameTeamClazz;
    private final Class<? extends GamePlayer> gamePlayerClazz;
    private final boolean countsAchievements;
    public boolean isRunning;
    public GameState state = GameState.IDLE;
    private int startTime;
    private int endTime;

    /**
     * Which run() chain is the live one.
     *
     * <p>A game re-schedules itself ({@code run(this, 1000)}) and stops only when it finds
     * the state IDLE. stop() sets IDLE, but a tick scheduled before that is already in the
     * queue: if initialise() and start() come first - a wired control clock sending STOP
     * then START, which a repeater can do twice a second - that tick wakes to a RUNNING
     * game and carries on, while start() has begun a chain of its own. The chains add up
     * without limit, each one cycling the game again per second, until the pool is full.
     *
     * <p>start() bumps this, and a tick scheduled by an older chain exits instead of
     * running.
     */
    private final java.util.concurrent.atomic.AtomicInteger generation =
            new java.util.concurrent.atomic.AtomicInteger();

    private static polaris.threading.ThreadPooling threading() {
        return Emulator.getThreading();
    }

    public Game(
            Class<? extends GameTeam> gameTeamClazz,
            Class<? extends GamePlayer> gamePlayerClazz,
            Room room,
            boolean countsAchievements) {
        this.gameTeamClazz = gameTeamClazz;
        this.gamePlayerClazz = gamePlayerClazz;
        this.room = room;
        this.countsAchievements = countsAchievements;
    }

    public abstract void initialise();

    /**
     * Takes {@code user} out of the game of another kind they are playing in this room, so a team gate of one game
     * cannot leave them a member of two games at once.
     */
    public static void leaveOtherGame(Room room, User user, Class<? extends Game> target) {
        if (room == null || user == null) return;

        Class<? extends Game> current = user.getUserInfo().getCurrentGame();
        if (current == null || current == target) return;

        Game other = room.getGame(current);
        if (other != null) {
            other.removeUser(user);
        }
    }

    public boolean addUser(User user, GameTeamColors teamColor) {
        try {
            if (user != null) {
                if (Emulator.getPluginManager().isRegistered(GameUserJoinEvent.class, true)) {
                    Event gameUserJoinEvent = new GameUserJoinEvent(this, user);
                    Emulator.getPluginManager().fireEvent(gameUserJoinEvent);
                    if (gameUserJoinEvent.isCancelled()) return false;
                }

                synchronized (this.teams) {
                    GameTeam team = this.getTeam(teamColor);
                    if (team == null) {
                        team = this.gameTeamClazz
                                .getDeclaredConstructor(GameTeamColors.class)
                                .newInstance(teamColor);
                        this.addTeam(team);
                    }

                    GamePlayer player = this.gamePlayerClazz
                            .getDeclaredConstructor(User.class, GameTeamColors.class)
                            .newInstance(user, teamColor);
                    team.addMember(player);
                    user.getUserInfo().setCurrentGame(this.getClass());
                    user.getUserInfo().setGamePlayer(player);
                }
                user.getClient().sendResponse(new GuideSessionPartnerIsPlayingComposer(true));
                return true;
            }
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
        }

        return false;
    }

    public void removeUser(User user) {
        if (user != null) {
            if (Emulator.getPluginManager().isRegistered(GameUserLeaveEvent.class, true)) {
                Event gameUserLeaveEvent = new GameUserLeaveEvent(this, user);
                Emulator.getPluginManager().fireEvent(gameUserLeaveEvent);
                if (gameUserLeaveEvent.isCancelled()) return;
            }

            GameTeam team = this.getTeamForUser(user);
            if (team != null && team.isMember(user)) {
                if (user.getUserInfo().getGamePlayer() != null) {
                    GamePlayer leaving = user.getUserInfo().getGamePlayer();
                    team.removeMember(leaving);
                    // The team total counts its current members only: what a player earned in a running game
                    // stays with the team when they leave, as their locked tiles do (it used to drop from the
                    // scoreboard and could hand the win to the other team).
                    if (this.state != GameState.IDLE) {
                        team.addTeamScore(leaving.getScore());
                    }
                    if (user.getUserInfo().getGamePlayer() != null) {
                        user.getUserInfo().getGamePlayer().reset();
                    }
                }

                user.getUserInfo().setCurrentGame(null);
                user.getUserInfo().setGamePlayer(null);
                user.getClient().sendResponse(new GuideSessionPartnerIsPlayingComposer(false));
                // Stepping off and on a team gate after a round used to count "GamePlayed" every time.
                boolean playedRound =
                        this.roundPlayers.remove(user.getUserInfo().getId());
                if (this.countsAchievements && this.endTime > this.startTime && playedRound) {
                    AchievementManager.progressAchievement(
                            user,
                            Emulator.getGameEnvironment()
                                    .getAchievementManager()
                                    .getAchievement("GamePlayed"));
                }
            }
        }
    }

    public void start() {
        this.isRunning = false;
        this.generation.incrementAndGet();
        this.state = GameState.RUNNING;
        this.startTime = Emulator.getIntUnixTimestamp();

        if (Emulator.getPluginManager().isRegistered(GameStartedEvent.class, true)) {
            Event gameStartedEvent = new GameStartedEvent(this);
            Emulator.getPluginManager().fireEvent(gameStartedEvent);
        }

        for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(WiredBlob.class)) {
            ((WiredBlob) item).onGameStart(this.room);
        }

        this.roundPlayers.clear();
        for (GameTeam team : this.teams.values()) {
            team.resetScores();
            for (GamePlayer player : team.getMembers()) {
                if (player.getUser() != null) {
                    this.roundPlayers.add(player.getUser().getUserInfo().getId());
                }
            }
        }
    }

    /** The points the players scored themselves, without what wired boxes gave them. */
    static int playedPoints(Collection<GameTeam> teams) {
        int points = 0;
        for (GameTeam team : teams) {
            for (GamePlayer player : team.getMembers()) {
                points += Math.max(0, player.getScoreAchievementValue());
            }
        }
        return points;
    }

    public void onEnd() {
        this.endTime = Emulator.getIntUnixTimestamp();

        this.saveScores();

        int totalPointsGained =
                this.teams.values().stream().mapToInt(GameTeam::getTotalScore).sum();

        // The author's experience counts the points players scored themselves: the team total also holds
        // what Give Score boxes handed out, so an owner playing alone with a repeater earned unbounded
        // achievement progress.
        User roomOwner = Emulator.getGameEnvironment().getUserManager().getUser(this.room.getOwnerId());
        int playedPoints = playedPoints(this.teams.values());
        if (roomOwner != null && playedPoints > 0) {
            AchievementManager.progressAchievement(
                    roomOwner,
                    Emulator.getGameEnvironment().getAchievementManager().getAchievement("GameAuthorExperience"),
                    playedPoints);
        }

        Set<GameTeam> winningTeams = totalPointsGained > 0 ? winningTeams(this.teams.values()) : Set.of();

        for (GameTeam winningTeam : winningTeams) {
            for (GamePlayer player : winningTeam.getMembers()) {
                WiredManager.triggerTeamWins(this.room, player.getUser().getRoomUnit());

                User winner = player.getUser();
                if (winner != null) {
                    // The winner's experience, which went to the room owner instead.
                    AchievementManager.progressAchievement(
                            winner,
                            Emulator.getGameEnvironment()
                                    .getAchievementManager()
                                    .getAchievement("GamePlayerExperience"));
                }
            }
        }

        if (!winningTeams.isEmpty()) {
            for (GameTeam team : this.teams.values()) {
                if (winningTeams.contains(team)) continue;

                for (GamePlayer player : team.getMembers()) {
                    WiredManager.triggerTeamLoses(this.room, player.getUser().getRoomUnit());
                }
            }
        }

        this.writeHighscores();

        for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(InteractionWiredHighscore.class)) {
            ((InteractionWiredHighscore) item).reloadData();
            this.room.updateItem(item);
        }

        for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(WiredBlob.class)) {
            ((WiredBlob) item).onGameEnd(this.room);
        }
    }

    /**
     * The teams with the top score, all of them on a tie, none when nobody scored. A strict "higher than" over the
     * teams map handed a tie to whichever team the map gave first (its wired "team wins" and winner achievement),
     * while the high score boards counted every tied team as a winner.
     */
    protected static Set<GameTeam> winningTeams(Collection<GameTeam> teams) {
        int topScore = 0;
        for (GameTeam team : teams) {
            topScore = Math.max(topScore, team.getTotalScore());
        }

        Set<GameTeam> winners = new HashSet<>();
        if (topScore <= 0) return winners;

        for (GameTeam team : teams) {
            if (team.getTotalScore() == topScore) winners.add(team);
        }

        return winners;
    }

    public abstract void run();

    public void pause() {
        if (this.state.equals(GameState.RUNNING)) {
            this.state = GameState.PAUSED;
        }
    }

    public void unpause() {
        if (this.state.equals(GameState.PAUSED)) {
            this.state = GameState.RUNNING;
        }
    }

    /**
     * Schedules this game's next tick, as part of the chain the caller belongs to.
     *
     * <p>A tick whose chain has been replaced by a later start() is dropped, so only one
     * chain is ever live. Use this instead of scheduling the game directly.
     */
    protected void scheduleTick(int millis) {
        int chain = this.generation.get();
        threading()
                .run(
                        () -> {
                            if (this.generation.get() != chain) {
                                return;
                            }
                            this.run();
                        },
                        millis);
    }

    public void stop() {
        this.state = GameState.IDLE;

        boolean gamesActive = false;
        for (InteractionGameTimer timer :
                room.getRoomSpecialTypes().getGameTimers().values()) {
            if (timer.isRunning()) {
                gamesActive = true;
                break;
            }
        }

        if (gamesActive) {
            return;
        }

        if (Emulator.getPluginManager().isRegistered(GameStoppedEvent.class, true)) {
            Event gameStoppedEvent = new GameStoppedEvent(this);
            Emulator.getPluginManager().fireEvent(gameStoppedEvent);
        }
    }

    public void dispose() {
        for (GameTeam team : this.teams.values()) {
            team.clearMembers();
        }
        this.teams.clear();

        this.stop();
    }

    private void saveScores() {
        if (this.room == null) return;

        Map<GameTeamColors, GameTeam> teamsCopy = new HashMap<>();
        teamsCopy.putAll(this.teams);

        for (Map.Entry<GameTeamColors, GameTeam> teamEntry : teamsCopy.entrySet()) {
            threading().runPersistence(new SaveScoreForTeam(teamEntry.getValue(), this));
        }
    }

    public GameTeam getTeamForUser(User user) {
        if (user != null) {
            synchronized (this.teams) {
                for (GameTeam team : this.teams.values()) {
                    if (team.isMember(user)) {
                        return team;
                    }
                }
            }
        }

        return null;
    }

    public GameTeam getTeam(GameTeamColors teamColor) {
        synchronized (this.teams) {
            return this.teams.get(teamColor);
        }
    }

    public void addTeam(GameTeam team) {
        synchronized (this.teams) {
            this.teams.put(team.teamColor, team);
        }
    }

    public Room getRoom() {
        return this.room;
    }

    public int getStartTime() {
        return this.startTime;
    }

    public Class<? extends GameTeam> getGameTeamClass() {
        return gameTeamClazz;
    }

    public Class<? extends GamePlayer> getGamePlayerClass() {
        return gamePlayerClazz;
    }

    public Map<GameTeamColors, GameTeam> getTeams() {
        return teams;
    }

    public boolean isCountsAchievements() {
        return countsAchievements;
    }

    public GameState getState() {
        return state;
    }

    /**
     * Writes the round into every high score board of the room, each by its own kind. The points boards get a
     * team's points when it scored; most-wins counts a win for every team that shares the top, non-zero score; the
     * fastest and longest time boards store the length of the round in seconds for every team, also one without
     * points.
     */
    private void writeHighscores() {
        int topScore = 0;
        for (GameTeam team : this.teams.values()) {
            topScore = Math.max(topScore, team.getTotalScore());
        }
        int roundSeconds = Math.max(0, this.endTime - this.startTime);
        int now = Emulator.getIntUnixTimestamp();

        for (GameTeam team : this.teams.values()) {
            if (team.getMembers().isEmpty()) continue;

            int points = team.getTotalScore();
            boolean top = topScore > 0 && points == topScore;
            List<Integer> userIds = team.getMembers().stream()
                    .map(m -> m.getUser().getUserInfo().getId())
                    .collect(Collectors.toList());

            for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(InteractionWiredHighscore.class)) {
                WiredHighscoreScoreType kind = ((InteractionWiredHighscore) item).scoreType;
                if (!writesBoard(kind, points, top)) continue;

                Emulator.getGameEnvironment()
                        .getItemManager()
                        .getHighscoreManager()
                        .addHighscoreData(new WiredHighscoreDataEntry(
                                item.getId(), userIds, boardScore(kind, points, roundSeconds), top, now));
            }
        }
    }

    /** What a board of this kind stores for a team: the length of the round on a time board, else its points. */
    static int boardScore(WiredHighscoreScoreType kind, int points, int roundSeconds) {
        return isTimeBoard(kind) ? roundSeconds : points;
    }

    /** A time board takes every team; the other boards a team that scored or shares the top score. */
    static boolean writesBoard(WiredHighscoreScoreType kind, int points, boolean top) {
        return isTimeBoard(kind) || top || points > 0;
    }

    private static boolean isTimeBoard(WiredHighscoreScoreType kind) {
        return kind == WiredHighscoreScoreType.FASTESTTIME || kind == WiredHighscoreScoreType.LONGESTTIME;
    }
}
