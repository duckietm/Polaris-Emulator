package polaris.hotel.pets;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.games.football.InteractionFootball;
import polaris.hotel.items.interactions.pets.InteractionPetToy;
import polaris.hotel.items.interactions.pets.InteractionPetTree;
import polaris.hotel.pets.actions.ActionFree;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessage;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomPetMovementDisableSupport;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.ISerialize;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.rooms.pets.PetLevelUpComposer;
import polaris.messages.outgoing.rooms.pets.PetLevelUpdatedComposer;
import polaris.messages.outgoing.rooms.pets.RoomPetExperienceComposer;
import polaris.messages.outgoing.rooms.pets.RoomPetRespectComposer;
import polaris.messages.outgoing.rooms.users.RoomUserRemoveComposer;
import polaris.messages.outgoing.rooms.users.RoomUserTalkComposer;
import polaris.plugin.events.pets.PetTalkEvent;

public class Pet implements ISerialize, Runnable {
    /** Room unit flag of a pet that walks to where a wired box sent it. */
    public static final String SENT_BY_WIRED_KEY = "wired.pet_move";

    private static final Logger LOGGER = LoggerFactory.getLogger(Pet.class);

    public static final AtomicInteger GLOBAL_FOOTBALL_PET_COUNT = new AtomicInteger(0);
    public int levelThirst;
    public int levelHunger;
    public boolean needsUpdate = false;
    public boolean packetUpdate = false;
    protected int id;
    protected int userId;
    protected Room room;
    protected String name;
    protected PetData petData;
    protected int race;
    protected String color;
    protected int happiness;
    protected int experience;
    protected int energy;
    protected int respect;
    protected int created;
    protected int level;
    RoomUnit roomUnit;
    private int chatTimeout;
    private int tickTimeout = Emulator.getIntUnixTimestamp();
    private int happinessDelay = Emulator.getIntUnixTimestamp();
    private int gestureTickTimeout = Emulator.getIntUnixTimestamp();
    private int randomActionTickTimeout = Emulator.getIntUnixTimestamp();
    private int postureTimeout = Emulator.getIntUnixTimestamp();
    private int stayStartedAt = 0;
    private int idleCommandTicks = 0;
    private int freeCommandTicks = -1;
    private InteractionFootball cachedBall = null;

    /** Just under the 1.1 s after which the client's training buttons can be pressed again. */
    static final int DEFAULT_COMMAND_COOLDOWN_MS = 1000;

    // Command cooldown tracking to prevent spam
    private int lastCommandId = -1;
    private long lastCommandTime = 0;
    private int sameCommandCount = 0;

    // New managers for improved pet behavior
    private PetStatsManager statsManager;
    private PetBehaviorManager behaviorManager;

    private PetTasks task = PetTasks.FREE;

    private boolean muted = false;

    public Pet(ResultSet set) throws SQLException {
        super();
        this.id = set.getInt("id");
        this.userId = set.getInt("user_id");
        this.room = null;
        this.name = set.getString("name");
        this.petData = Emulator.getGameEnvironment().getPetManager().getPetData(set.getInt("type"));
        if (this.petData == null) {
            LOGGER.error(
                    "WARNING! Missing pet data for type: {}! Insert a new entry into the pet_actions table for this type!",
                    set.getInt("type"));
            this.petData = Emulator.getGameEnvironment().getPetManager().getPetData(0);
        }
        this.race = set.getInt("race");
        this.experience = set.getInt("experience");
        this.happiness = set.getInt("happiness");
        this.energy = set.getInt("energy");
        this.respect = set.getInt("respect");
        this.created = set.getInt("created");
        this.color = set.getString("color");
        this.levelThirst = set.getInt("thirst");
        this.levelHunger = set.getInt("hunger");
        this.level = PetManager.getLevel(this.experience);

        // Initialize managers
        this.statsManager = new PetStatsManager(this);
        this.behaviorManager = new PetBehaviorManager(this);
    }

    public Pet(int type, int race, String color, String name, int userId) {
        this.id = 0;
        this.userId = userId;
        this.room = null;
        this.name = name;
        this.petData = Emulator.getGameEnvironment().getPetManager().getPetData(type);

        if (this.petData == null) {
            LOGGER.warn(
                    "Missing pet data for type: {}! Insert a new entry into the pet_actions table for this type!",
                    type);
        }

        this.race = race;
        this.color = color;
        this.experience = 0;
        this.happiness = 100;
        this.energy = 100;
        this.respect = 0;
        this.levelThirst = 0;
        this.levelHunger = 0;
        this.created = Emulator.getIntUnixTimestamp();
        this.level = 1;

        // Initialize managers
        this.statsManager = new PetStatsManager(this);
        this.behaviorManager = new PetBehaviorManager(this);
    }

    protected void say(String message) {
        if (this.roomUnit != null && this.room != null && !this.room.isMuteAllPets() && !message.isEmpty()) {
            RoomChatMessage chatMessage = new RoomChatMessage(message, this.roomUnit, RoomChatMessageBubbles.NORMAL);
            PetTalkEvent talkEvent = new PetTalkEvent(this, chatMessage);
            if (!Emulator.getPluginManager().fireEvent(talkEvent).isCancelled()) {
                this.room.petChat(new RoomUserTalkComposer(chatMessage).compose());
            }
        }
    }

    public void say(PetVocal vocal) {
        if (vocal != null) this.say(vocal.message);
    }

    public void addEnergy(int amount) {
        this.energy += amount;

        if (this.energy > PetManager.maxEnergy(this.level)) this.energy = PetManager.maxEnergy(this.level);

        if (this.energy < 0) this.energy = 0;
    }

    public void addHappiness(int amount) {
        this.happiness += amount;

        if (this.happiness > 100) this.happiness = 100;

        if (this.happiness < 0) this.happiness = 0;
    }

    public int getRespect() {
        return this.respect;
    }

    public void addRespect() {
        this.respect++;
    }

    public int daysAlive() {
        return (Emulator.getIntUnixTimestamp() - this.created) / 86400;
    }

    public String bornDate() {
        return formatBornDate(this.created, TimeZone.getDefault());
    }

    /** {@code created} is a unix timestamp in seconds; the date reads day/month/year with the month from 1. */
    static String formatBornDate(int created, TimeZone zone) {
        Calendar cal = Calendar.getInstance(zone);
        cal.setTimeInMillis(created * 1000L);

        return cal.get(Calendar.DAY_OF_MONTH) + "/" + (cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.YEAR);
    }

    @Override
    public void run() {
        if (!this.needsUpdate) return;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            this.save(connection);
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public void save(Connection connection) throws SQLException {
        if (!this.needsUpdate) return;
        if (this.id > 0) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users_pets SET room_id = ?, experience = ?, energy = ?, respect = ?, x = ?, y = ?, z = ?, rot = ?, hunger = ?, thirst = ?, happiness = ?, created = ? WHERE id = ?")) {
                statement.setInt(1, (this.room == null ? 0 : this.room.getId()));
                statement.setInt(2, this.experience);
                statement.setInt(3, this.energy);
                statement.setInt(4, this.respect);
                statement.setInt(5, this.roomUnit != null ? this.roomUnit.getX() : 0);
                statement.setInt(6, this.roomUnit != null ? this.roomUnit.getY() : 0);
                statement.setDouble(7, this.roomUnit != null ? this.roomUnit.getZ() : 0.0);
                statement.setInt(
                        8,
                        this.roomUnit != null ? this.roomUnit.getBodyRotation().getValue() : 0);
                statement.setInt(9, this.levelHunger);
                statement.setInt(10, this.levelThirst);
                statement.setInt(11, this.happiness);
                statement.setInt(12, this.created);
                statement.setInt(13, this.id);
                if (statement.executeUpdate() != 1) throw new SQLException("Unable to update pet " + this.id);
            }
        } else if (this.id == 0) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users_pets (user_id, room_id, name, race, type, color, experience, energy, respect, created) VALUES (?, 0, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, this.userId);
                statement.setString(2, this.name);
                statement.setInt(3, this.race);
                statement.setInt(4, this.petData == null ? 0 : this.petData.getType());
                statement.setString(5, this.color);
                statement.setInt(6, this.experience);
                statement.setInt(7, this.energy);
                statement.setInt(8, this.respect);
                statement.setInt(9, this.created);
                statement.executeUpdate();
                try (ResultSet set = statement.getGeneratedKeys()) {
                    if (!set.next()) throw new SQLException("Unable to create pet");
                    this.id = set.getInt(1);
                }
            } catch (SQLException e) {
                this.id = 0;
                throw e;
            }
        }
        this.needsUpdate = false;
    }

    public void cycle() {
        // Guard clause for null room or roomUnit
        if (this.room == null || this.roomUnit == null) {
            return;
        }

        this.idleCommandTicks++;

        int time = Emulator.getIntUnixTimestamp();
        if (this.task != PetTasks.RIDE) {
            if (time - this.gestureTickTimeout > 5 && this.roomUnit.hasStatus(RoomUnitStatus.GESTURE)) {
                this.roomUnit.removeStatus(RoomUnitStatus.GESTURE);
                this.packetUpdate = true;
            }

            if (time - this.postureTimeout > 1 && this.task == null) {
                this.clearPosture();
                this.postureTimeout = time + 120;
            }

            if (this.freeCommandTicks > 0) {
                this.freeCommandTicks--;

                if (this.freeCommandTicks == 0) {
                    this.freeCommand();
                }
            }

            if (!this.roomUnit.isWalking()) {
                if (this.roomUnit.getCacheable().remove(SENT_BY_WIRED_KEY) != null) {
                    this.roomUnit.setWalkTimeOut(
                            time + ThreadLocalRandom.current().nextInt(3));
                }

                if (this.roomUnit.getWalkTimeOut() < time
                        && this.canWalk()
                        && !RoomPetMovementDisableSupport.isActive(this.room)) {
                    RoomTile tile = this.room.getRandomWalkableTile();

                    if (tile != null) {
                        this.roomUnit.setGoalLocation(tile);
                    }
                }

                if (this.task == PetTasks.NEST || this.task == PetTasks.DOWN) {
                    if (this.levelHunger > 0) this.levelHunger--;

                    if (this.levelThirst > 0) this.levelThirst--;

                    // Check if we're about to reach max energy before adding
                    int maxEnergy = PetManager.maxEnergy(this.level);
                    boolean wasResting = this.energy < maxEnergy;

                    // Nest gives faster regeneration than resting on floor
                    int energyGain = (this.task == PetTasks.NEST) ? 5 : 2;
                    this.addEnergy(energyGain);

                    this.addHappiness(1);

                    // Wake up when fully rested
                    if (wasResting && this.energy >= maxEnergy) {
                        this.roomUnit.removeStatus(RoomUnitStatus.LAY);
                        this.roomUnit.setCanWalk(true);
                        RoomTile tile = RoomPetMovementDisableSupport.isActive(this.room)
                                ? null
                                : this.room.getRandomWalkableTile();
                        if (tile != null) {
                            this.roomUnit.setGoalLocation(tile);
                        }
                        this.task = null;
                        this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.ENERGY.getKey());
                        this.gestureTickTimeout = time;
                        this.say(this.petData.randomVocal(PetVocalsType.GENERIC_HAPPY));
                    }
                } else if (time - this.tickTimeout >= 5) {
                    // tickTimeout holds a unix timestamp, like gestureTickTimeout above. Compared bare it was
                    // always over 5, so hunger and thirst climbed on every cycle instead of every 5 seconds.
                    if (this.levelHunger < 100) this.levelHunger++;

                    if (this.levelThirst < 100) this.levelThirst++;

                    if (this.energy < PetManager.maxEnergy(this.level)) this.energy++;

                    this.tickTimeout = time;
                }

                if (this.task == PetTasks.STAY && Emulator.getIntUnixTimestamp() - this.stayStartedAt >= 120) {
                    this.task = null;
                    this.getRoomUnit().setCanWalk(true);
                }

                if (this.task == PetTasks.PLAY_FOOTBALL) {
                    this.chaseBall();
                }
            } else {
                int timeout = Emulator.getRandom().nextInt(10) * 2;
                this.roomUnit.setWalkTimeOut(timeout < 20 ? 20 + time : timeout + time);

                if (this.energy >= 2) this.addEnergy(-1);

                if (this.levelHunger < 100) this.levelHunger++;

                if (this.levelThirst < 100) this.levelThirst++;

                if (this.happiness > 0 && time - this.happinessDelay >= 30) {
                    this.happiness--;
                    this.happinessDelay = time;
                }
            }

            if (time - this.gestureTickTimeout > 15) {
                this.updateGesture(time);
            } else if (time - this.randomActionTickTimeout > 30) {
                this.randomAction();
                this.randomActionTickTimeout = time + (10 * Emulator.getRandom().nextInt(60));
            }

            // A silenced pet only stops talking: it still eats, drinks, sleeps and plays when it needs to.
            if (this.chatTimeout <= time) {
                if (this.energy <= 30) {
                    this.sayUnlessMuted(this.petData.randomVocal(PetVocalsType.TIRED));
                    if (this.energy <= 10) this.findNest();
                } else if (this.happiness > 85) {
                    this.sayUnlessMuted(this.petData.randomVocal(PetVocalsType.GENERIC_HAPPY));
                } else if (this.happiness < 15) {
                    this.sayUnlessMuted(this.petData.randomVocal(PetVocalsType.GENERIC_SAD));
                    // When bored and has energy, try to find a toy to play with
                    if (this.energy > 40 && this.task == null) {
                        this.findToy();
                    }
                } else if (this.happiness < 40
                        && this.energy > 50
                        && this.task == null
                        && Emulator.getRandom().nextInt(100) < 30) {
                    // 30% chance to seek toy when moderately bored
                    this.findToy();
                } else if (this.levelHunger > 50) {
                    this.sayUnlessMuted(this.petData.randomVocal(PetVocalsType.HUNGRY));
                    this.eat();
                } else if (this.levelThirst > 50) {
                    this.sayUnlessMuted(this.petData.randomVocal(PetVocalsType.THIRSTY));
                    this.drink();
                }

                int timeOut = Emulator.getRandom().nextInt(30);
                this.chatTimeout = time + (timeOut < 3 ? 30 : timeOut);
            }
        }
    }

    private void sayUnlessMuted(PetVocal vocal) {
        if (!this.muted) this.say(vocal);
    }

    public void handleCommand(PetCommand command, User user, String[] data) {
        this.idleCommandTicks = 0;

        // A command to a ridden horse first puts the rider down, so the rider is never left floating where the
        // horse stood; "free" is ignored while somebody rides.
        if (this instanceof RideablePet rideable && rideable.getRider() != null) {
            if (ignoredWhileRidden(command)) return;
            rideable.getRider().getUserInfo().dismountPet();
        }

        if (this.task == PetTasks.STAY) {
            this.stayStartedAt = 0;
            this.task = null;
            this.getRoomUnit().setCanWalk(true);
        }

        if (this.task == PetTasks.PLAY_FOOTBALL) {
            this.setTask(null);
            this.getRoomUnit().setCanWalk(true);
        }

        command.handle(this, user, data);
    }

    /** The command a ridden pet does not listen to: being set free. */
    static boolean ignoredWhileRidden(PetCommand command) {
        return command != null && command.action instanceof ActionFree;
    }

    private void chaseBall() {
        RoomTile petTile = this.roomUnit.getCurrentLocation();
        if (petTile == null) {
            this.setTask(PetTasks.FREE);
            return;
        }

        if (this.cachedBall != null && this.cachedBall.getRoomId() != this.room.getId()) {
            this.cachedBall = null;
            this.setTask(PetTasks.FREE);
            return;
        }

        if (this.cachedBall != null && this.cachedBall.isMoving()) {
            return;
        }

        if (this.cachedBall == null) {
            InteractionFootball nearest = null;
            double nearestDistance = Double.MAX_VALUE;
            for (UserItem item : this.room.getFloorItems()) {
                if (item instanceof InteractionFootball ball) {
                    RoomTile ballTile = this.room.getLayout().getTile(ball.getX(), ball.getY());
                    if (ballTile != null) {
                        double dist = petTile.distance(ballTile);
                        if (dist < nearestDistance) {
                            nearestDistance = dist;
                            nearest = ball;
                        }
                    }
                }
            }
            if (nearest == null) {
                // No ball in room — stop playing
                this.setTask(PetTasks.FREE);
                return;
            }
            this.cachedBall = nearest;
        }

        RoomTile ballTile = this.room.getLayout().getTile(this.cachedBall.getX(), this.cachedBall.getY());
        if (RoomLayout.tilesAdjecent(petTile, ballTile)) {
            // Adjacent — kick the ball
            this.cachedBall.petKick(this.room, this.roomUnit);
        } else {
            // Still walking toward the ball
            this.roomUnit.setGoalLocation(ballTile);
        }
    }

    public boolean canWalk() {
        if (this.task == null) return true;

        switch (this.task) {
            case DOWN:
            case FLAT:
            case HERE:
            case SIT:
            case BEG:
            case PLAY:
            case PLAY_FOOTBALL:
            case PLAY_DEAD:
            case FOLLOW:
            case FOLLOW_LEFT:
            case FOLLOW_RIGHT:
            case JUMP:
            case STAND:
            case NEST:
            case RIDE:
            case STAY:
                return false;
            default:
                break;
        }

        return true;
    }

    public void clearPosture() {
        Map<RoomUnitStatus, String> keys = new HashMap<>();

        if (this.roomUnit.hasStatus(RoomUnitStatus.MOVE))
            keys.put(RoomUnitStatus.MOVE, this.roomUnit.getStatus(RoomUnitStatus.MOVE));

        if (this.roomUnit.hasStatus(RoomUnitStatus.SIT))
            keys.put(RoomUnitStatus.SIT, this.roomUnit.getStatus(RoomUnitStatus.SIT));

        if (this.roomUnit.hasStatus(RoomUnitStatus.LAY))
            keys.put(RoomUnitStatus.LAY, this.roomUnit.getStatus(RoomUnitStatus.LAY));

        if (this.roomUnit.hasStatus(RoomUnitStatus.GESTURE))
            keys.put(RoomUnitStatus.GESTURE, this.roomUnit.getStatus(RoomUnitStatus.GESTURE));

        if (this.task == null) {
            boolean isDead = this.roomUnit.hasStatus(RoomUnitStatus.RIP);

            this.roomUnit.clearStatus();

            if (isDead) this.roomUnit.setStatus(RoomUnitStatus.RIP, "");
            for (Map.Entry<RoomUnitStatus, String> entry : keys.entrySet()) {
                this.roomUnit.setStatus(entry.getKey(), entry.getValue());
            }

            if (!keys.isEmpty()) this.packetUpdate = true;
        }
    }

    public void updateGesture(int time) {
        this.gestureTickTimeout = time;
        if (this.energy < 30) {
            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.TIRED.getKey());
            this.findNest();
        } else if (this.happiness == 100) {
            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.LOVE.getKey());
        } else if (this.happiness >= 90) {
            this.randomHappyAction();
            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.HAPPY.getKey());
        } else if (this.happiness <= 5) {
            this.randomSadAction();
            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.SAD.getKey());
        } else if (this.levelHunger > 80) {
            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.HUNGRY.getKey());
            this.eat();
        } else if (this.levelThirst > 80) {
            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.THIRSTY.getKey());
            this.drink();
        } else if (this.idleCommandTicks > 240) {
            this.idleCommandTicks = 0;

            this.roomUnit.setStatus(RoomUnitStatus.GESTURE, PetGestures.QUESTION.getKey());
        }
    }

    @Override
    public void serialize(ServerMessage message) {
        message.appendInt(this.id);
        message.appendString(this.name);
        if (this.petData != null) {
            message.appendInt(this.petData.getType());
        } else {
            message.appendInt(-1);
        }
        message.appendInt(this.race);
        message.appendString(this.color);
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(this.level);
        // Rarity level; only monster plants have one.
        message.appendInt(-1);
    }

    /** Whether the pet may sit or lie down; a saddled horse may not. */
    public boolean canSitOrLie() {
        return true;
    }

    public void findNest() {
        if (!this.canSitOrLie()) return;
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return;
        }
        UserItem item = this.petData.randomNest(this.room.getRoomSpecialTypes().getNests());
        this.roomUnit.setCanWalk(true);
        if (item != null) {
            this.roomUnit.setGoalLocation(this.room.getLayout().getTile(item.getX(), item.getY()));
        } else {
            this.roomUnit.setStatus(
                    RoomUnitStatus.LAY,
                    this.room.getStackHeight(this.roomUnit.getX(), this.roomUnit.getY(), false) + "");
            this.say(this.petData.randomVocal(PetVocalsType.SLEEPING));
            this.setTask(PetTasks.DOWN);
        }
    }

    /**
     * Finds a suitable drink item for this pet in the current room.
     * @return The drink Item if found, null otherwise
     */
    public Item findDrink() {
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return null;
        }
        UserItem drinkItem =
                this.petData.randomDrinkItem(this.room.getRoomSpecialTypes().getPetDrinks());
        return drinkItem != null ? drinkItem.getBaseItem() : null;
    }

    /**
     * Finds a suitable food item for this pet in the current room.
     * @return The food Item if found, null otherwise
     */
    public Item findFood() {
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return null;
        }
        UserItem foodItem =
                this.petData.randomFoodItem(this.room.getRoomSpecialTypes().getPetFoods());
        return foodItem != null ? foodItem.getBaseItem() : null;
    }

    /**
     * Makes the pet walk to a drink item and drink from it.
     */
    public void drink() {
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return;
        }
        UserItem item =
                this.petData.randomDrinkItem(this.room.getRoomSpecialTypes().getPetDrinks());
        if (item != null) {
            this.roomUnit.setCanWalk(true);
            this.roomUnit.setGoalLocation(this.room.getLayout().getTile(item.getX(), item.getY()));
        }
    }

    /**
     * Makes the pet walk to a food item and eat from it.
     */
    public void eat() {
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return;
        }
        UserItem item =
                this.petData.randomFoodItem(this.room.getRoomSpecialTypes().getPetFoods());
        if (item != null) {
            this.roomUnit.setCanWalk(true);
            this.roomUnit.setGoalLocation(this.room.getLayout().getTile(item.getX(), item.getY()));
        }
    }

    public void findToy() {
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return;
        }

        // Get all pet toys in the room
        Set<InteractionPetToy> toys = this.room.getRoomSpecialTypes().getPetToys();
        if (toys.isEmpty()) {
            return;
        }

        // First try to find a toy this pet can use
        UserItem item = this.petData.randomToyItem(toys);

        // If no compatible toy found, just pick any toy in the room
        if (item == null) {
            for (InteractionPetToy toy : toys) {
                item = toy;
                break;
            }
        }

        if (item != null) {
            this.roomUnit.setCanWalk(true);
            this.setTask(PetTasks.PLAY);
            this.roomUnit.setGoalLocation(this.room.getLayout().getTile(item.getX(), item.getY()));
            this.say(this.petData.randomVocal(PetVocalsType.PLAYFUL));
        }
    }

    /**
     * Finds a pet tree (for dragons/monkeys) and walks to it.
     * Used for hang, swing, ring of fire actions.
     */
    public void findTree() {
        this.findPetItem(PetTasks.FREE, InteractionPetTree.class);
    }

    /**
     * Finds a pet item of a specific type and walks to it.
     * Used for trampolines, trees, and other special pet furniture.
     * @param task The task to set on the pet
     * @param type The class type of the item to find
     * @return true if an item was found and pet is walking to it
     */
    public boolean findPetItem(PetTasks task, Class<? extends UserItem> type) {
        if (this.room == null || this.room.getRoomSpecialTypes() == null || this.petData == null) {
            return false;
        }

        UserItem item =
                this.petData.randomToyUserItem(this.room.getRoomSpecialTypes().getItemsOfType(type));

        if (item != null) {
            this.roomUnit.setCanWalk(true);
            this.setTask(task);
            if (this.getRoomUnit()
                            .getCurrentLocation()
                            .distance(this.room.getLayout().getTile(item.getX(), item.getY()))
                    == 0) {
                try {
                    item.onWalkOn(this.getRoomUnit(), this.getRoom(), null);
                } catch (Exception e) {
                    LOGGER.error("Walk-on of item ID ({}) failed for pet ID ({})", item.getId(), this.getId(), e);
                }
                return true;
            }
            this.roomUnit.setGoalLocation(this.room.getLayout().getTile(item.getX(), item.getY()));
            return true;
        }
        return false;
    }

    public void randomHappyAction() {
        if (this.petData.actionsHappy.length > 0) {
            this.roomUnit.setStatus(
                    RoomUnitStatus.fromString(
                            this.petData.actionsHappy[Emulator.getRandom().nextInt(this.petData.actionsHappy.length)]),
                    "");
        }
    }

    public void randomSadAction() {
        if (this.petData.actionsTired.length > 0) {
            this.roomUnit.setStatus(
                    RoomUnitStatus.fromString(
                            this.petData.actionsTired[Emulator.getRandom().nextInt(this.petData.actionsTired.length)]),
                    "");
        }
    }

    public void randomAction() {
        if (this.petData.actionsRandom.length > 0) {
            this.roomUnit.setStatus(
                    RoomUnitStatus.fromString(
                            this.petData
                                    .actionsRandom[Emulator.getRandom().nextInt(this.petData.actionsRandom.length)]),
                    "");
        }
    }

    public void addExperience(int amount) {
        this.experience += amount;

        if (this.room != null) {
            this.room.sendComposer(new RoomPetExperienceComposer(this, amount).compose());

            if (this.level < PetManager.experiences.length + 1
                    && this.experience >= PetManager.experiences[this.level - 1]) {
                this.levelUp();
            }
        }
    }

    protected void levelUp() {
        if (this.level >= PetManager.experiences.length + 1) return;

        if (this.experience > PetManager.experiences[this.level - 1]) {
            this.experience = PetManager.experiences[this.level - 1];
        }
        this.level++;
        this.say(this.petData.randomVocal(PetVocalsType.LEVEL_UP));
        this.addHappiness(100);
        this.roomUnit.setStatus(RoomUnitStatus.GESTURE, "exp");
        this.gestureTickTimeout = Emulator.getIntUnixTimestamp();
        User owner = Emulator.getGameEnvironment().getUserManager().getUser(this.userId);
        AchievementManager.progressAchievement(
                owner, Emulator.getGameEnvironment().getAchievementManager().getAchievement("PetLevelUp"));
        this.room.sendComposer(new PetLevelUpdatedComposer(this).compose());
        if (owner != null) {
            polaris.hotel.quests.QuestProgressEvents.progress(owner, polaris.hotel.quests.QuestGoalType.LEVEL_PET, 1);
        }

        // The room sees the pet change; only the owner is told about it, in a notification.
        if (owner != null && owner.getClient() != null) {
            owner.getClient().sendResponse(new PetLevelUpComposer(this));
        }
    }

    public void addThirst(int amount) {
        this.levelThirst += amount;

        if (this.levelThirst > 100) this.levelThirst = 100;

        if (this.levelThirst < 0) this.levelThirst = 0;
    }

    public void addHunger(int amount) {
        this.levelHunger += amount;

        if (this.levelHunger > 100) this.levelHunger = 100;

        if (this.levelHunger < 0) this.levelHunger = 0;
    }

    public void freeCommand() {
        this.setTask(null);
        this.roomUnit.setGoalLocation(this.getRoomUnit().getCurrentLocation());
        this.roomUnit.clearStatus();
        this.roomUnit.setCanWalk(true);
        this.say(this.petData.randomVocal(PetVocalsType.GENERIC_NEUTRAL));
    }

    public void scratched(User user) {
        this.addHappiness(10);
        this.addExperience(10);
        this.addRespect();
        this.needsUpdate = true;

        if (user != null) {
            // A monster plant can be treated with no points left; the count never goes below zero.
            if (user.getUserStats().petRespectPointsToGive > 0) user.getUserStats().petRespectPointsToGive--;
            user.getUserInfo().getCurrentRoom().sendComposer(new RoomPetRespectComposer(this).compose());
            polaris.hotel.quests.QuestProgressEvents.progress(user, polaris.hotel.quests.QuestGoalType.RESPECT_PET, 1);

            AchievementManager.progressAchievement(
                    user, Emulator.getGameEnvironment().getAchievementManager().getAchievement("PetRespectGiver"));
        }

        AchievementManager.progressAchievement(
                Emulator.getGameEnvironment().getUserManager().getUser(this.userId),
                Emulator.getGameEnvironment().getAchievementManager().getAchievement("PetRespectReceiver"));
    }

    public int getId() {
        return this.id;
    }

    public int getUserId() {
        return this.userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public Room getRoom() {
        return this.room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public PetData getPetData() {
        return this.petData;
    }

    public void setPetData(PetData petData) {
        this.petData = petData;
    }

    public int getRace() {
        return this.race;
    }

    public void setRace(int race) {
        this.race = race;
    }

    public String getColor() {
        return this.color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public int getHappiness() {
        return this.happiness;
    }

    public void setHappiness(int happiness) {
        this.happiness = happiness;
    }

    public int getExperience() {
        return this.experience;
    }

    public void setExperience(int experience) {
        this.experience = experience;
    }

    public int getEnergy() {
        return this.energy;
    }

    public void setEnergy(int energy) {
        this.energy = energy;
    }

    public int getMaxEnergy() {
        return this.level * 100;
    }

    public int getCreated() {
        return this.created;
    }

    public void setCreated(int created) {
        this.created = created;
    }

    public int getLevel() {
        return this.level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public RoomUnit getRoomUnit() {
        return this.roomUnit;
    }

    public void setRoomUnit(RoomUnit roomUnit) {
        this.roomUnit = roomUnit;
    }

    public PetTasks getTask() {
        return this.task;
    }

    public void setTask(PetTasks newTask) {
        if (this.task == PetTasks.PLAY_FOOTBALL && newTask != PetTasks.PLAY_FOOTBALL) {
            GLOBAL_FOOTBALL_PET_COUNT.decrementAndGet();
            this.cachedBall = null; // release cached ball reference
        } else if (this.task != PetTasks.PLAY_FOOTBALL && newTask == PetTasks.PLAY_FOOTBALL) {
            GLOBAL_FOOTBALL_PET_COUNT.incrementAndGet();
        }
        this.task = newTask;
    }

    public boolean isMuted() {
        return this.muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public int getLevelThirst() {
        return this.levelThirst;
    }

    public void setLevelThirst(int levelThirst) {
        this.levelThirst = levelThirst;
    }

    public int getLevelHunger() {
        return this.levelHunger;
    }

    public void setLevelHunger(int levelHunger) {
        this.levelHunger = levelHunger;
    }

    public void removeFromRoom() {
        removeFromRoom(false);
    }

    public void removeFromRoom(boolean dontSendPackets) {

        if (this.roomUnit != null && this.roomUnit.getCurrentLocation() != null) {
            this.roomUnit.getCurrentLocation().removeUnit(this.roomUnit);
        }

        if (!dontSendPackets) {
            room.sendComposer(new RoomUserRemoveComposer(this.roomUnit).compose());
            room.removePet(this.id);
        }

        this.roomUnit = null;
        this.room = null;
        this.needsUpdate = true;
    }

    public int getStayStartedAt() {
        return stayStartedAt;
    }

    public void setStayStartedAt(int stayStartedAt) {
        this.stayStartedAt = stayStartedAt;
    }

    /**
     * Gets the stats manager for this pet.
     * @return The PetStatsManager instance
     */
    public PetStatsManager getStatsManager() {
        return this.statsManager;
    }

    /**
     * Gets the behavior manager for this pet.
     * @return The PetBehaviorManager instance
     */
    public PetBehaviorManager getBehaviorManager() {
        return this.behaviorManager;
    }

    /**
     * Checks if a command can be executed based on cooldown and spam prevention.
     * @param commandId The command ID to check
     * @return true if the command can be executed, false if on cooldown
     */
    public boolean canExecuteCommand(int commandId) {
        long now = System.currentTimeMillis();
        int globalCooldownMs = Emulator.getConfig().getInt("pet.command.cooldown_ms", DEFAULT_COMMAND_COOLDOWN_MS);
        int maxSameCommandSpam = Emulator.getConfig().getInt("pet.command.max_same_spam", 3);
        int spamResetMs = Emulator.getConfig().getInt("pet.command.spam_reset_ms", 10000);

        // Global cooldown - applies to ALL commands to prevent switching between commands
        if (now - this.lastCommandTime < globalCooldownMs) {
            return false;
        }

        // Reset spam counter if enough time has passed
        if (now - this.lastCommandTime > spamResetMs) {
            this.sameCommandCount = 0;
        }

        // Check if same command is being spammed
        if (commandId == this.lastCommandId) {
            this.sameCommandCount++;

            // Pet gets annoyed if same command spammed too much
            if (this.sameCommandCount > maxSameCommandSpam) {
                return false;
            }
        } else {
            // Different command - reset counter but still subject to global cooldown
            this.sameCommandCount = 1;
        }

        return true;
    }

    /**
     * Records that a command was executed.
     * @param commandId The command ID that was executed
     */
    public void recordCommandExecution(int commandId) {
        this.lastCommandId = commandId;
        this.lastCommandTime = System.currentTimeMillis();
    }

    /**
     * Gets the number of times the same command has been repeated.
     * @return The spam count
     */
    public int getSameCommandCount() {
        return this.sameCommandCount;
    }
}
