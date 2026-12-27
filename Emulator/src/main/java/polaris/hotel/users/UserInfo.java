package polaris.hotel.users;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.database.SqlQueries;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.games.Game;
import polaris.hotel.games.GamePlayer;
import polaris.hotel.messenger.MessengerCategory;
import polaris.hotel.navigation.NavigatorSavedSearch;
import polaris.hotel.permissions.Rank;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.pets.RideablePet;
import polaris.hotel.rooms.PendingRoomEntry;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.profile.ProfileAvatarPose;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;

public class UserInfo implements Runnable {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserInfo.class);

    public boolean firstVisit = false;
    private String username;
    private String motto;
    private String look;
    private UserGender gender;
    private String mail;
    private boolean mailVerified;
    private String sso;
    private String ipRegister;
    private String ipLogin;
    private int id;
    private int accountCreated;
    private Rank rank;
    private int credits;
    private int lastOnline;
    private int homeRoom;
    private boolean online;
    private int InfostandBg;
    private int InfostandStand;
    private int InfostandOverlay;
    private int InfostandCardBg;
    private int InfostandBorder;
    private int profileBanner;
    private int profileAccent;
    private ProfileAvatarPose profileAvatarPose = ProfileAvatarPose.DEFAULT;
    private int loadingRoom;
    private Room currentRoom;
    private String roomEntryMethod = "door";
    private int roomEntryTeleportId = 0;
    private PendingRoomEntry pendingRoomEntry;
    private long lastRoomForwardAt;
    private int roomForwardGlowRoomId;
    private long roomForwardGlowExpiresAt;
    private int roomQueueId;
    private RideablePet riding;
    private Class<? extends Game> currentGame;
    private Int2IntOpenHashMap currencies;
    // Serializes in-memory wallet reads and writes. Durable wallet changes are
    // committed through EconomyLedger and then published to this snapshot.
    private final Object currencyLock = new Object();
    private final Object ledgerMutationLock = new Object();
    private GamePlayer gamePlayer;
    private volatile int photoRoomId;
    private volatile int photoTimestamp;
    private volatile String photoURL;
    private volatile String photoJSON;
    private int webPublishTimestamp;
    private int purchasedPhotoTimestamp;
    private String machineID;
    private List<NavigatorSavedSearch> savedSearches = new ArrayList<>();
    private List<MessengerCategory> messengerCategories = new ArrayList<>();

    public UserInfo(ResultSet set) {
        try {
            this.id = set.getInt("id");
            this.username = set.getString("username");
            this.motto = set.getString("motto");
            this.look = set.getString("look");
            this.gender = UserGender.valueOf(set.getString("gender"));
            this.mail = set.getString("mail");
            this.mailVerified = set.getBoolean("mail_verified");
            this.sso = set.getString("auth_ticket");
            this.ipRegister = set.getString("ip_register");
            this.ipLogin = set.getString("ip_current");
            this.rank = Emulator.getGameEnvironment().getPermissionsManager().getRank(set.getInt("rank"));

            if (this.rank == null) {
                LOGGER.error("No existing rank found with id " + set.getInt("rank")
                        + ". Make sure an entry in the permissions table exists.");
                LOGGER.warn(this.username + " has an invalid rank with id " + set.getInt("rank")
                        + ". Make sure an entry in the permissions table exists.");
                this.rank =
                        Emulator.getGameEnvironment().getPermissionsManager().getRank(1);
            }

            this.accountCreated = set.getInt("account_created");
            this.credits = Math.max(0, set.getInt("credits"));
            this.homeRoom = set.getInt("home_room");
            this.lastOnline = set.getInt("last_online");
            this.machineID = set.getString("machine_id");
            this.online = false;
            this.InfostandBg = set.getInt("background_id");
            this.InfostandStand = set.getInt("background_stand_id");
            this.InfostandOverlay = set.getInt("background_overlay_id");
            this.InfostandCardBg = set.getInt("background_card_id");
            try {
                this.InfostandBorder = set.getInt("background_border_id");
            } catch (SQLException _) {
                this.InfostandBorder = 0;
            }
            try {
                this.profileBanner = set.getInt("profile_banner_id");
                this.profileAccent = set.getInt("profile_accent_id");
            } catch (SQLException _) {
                this.profileBanner = 0;
                this.profileAccent = 0;
            }
            try {
                this.profileAvatarPose = ProfileAvatarPose.of(
                        set.getInt("profile_avatar_direction"),
                        set.getInt("profile_avatar_offset_x"),
                        set.getInt("profile_avatar_offset_y"));
            } catch (SQLException _) {
                this.profileAvatarPose = ProfileAvatarPose.DEFAULT;
            }
            this.currentRoom = null;
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        this.loadCurrencies();
        this.loadSavedSearches();
        this.loadMessengerCategories();
    }

    UserInfo(int id, int credits) {
        this.id = id;
        this.credits = WalletBalanceMath.requireValidBalance(credits);
        this.gender = UserGender.M;
        this.currencies = new Int2IntOpenHashMap();
    }

    private void loadCurrencies() {
        this.currencies = new Int2IntOpenHashMap();

        try {
            SqlQueries.forEach(
                    "SELECT * FROM users_currency WHERE user_id = ?",
                    rs -> this.currencies.put(rs.getInt("type"), Math.max(0, rs.getInt("amount"))),
                    this.id);
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    private void loadSavedSearches() {
        try {
            this.savedSearches = SqlQueries.query(
                    "SELECT * FROM users_saved_searches WHERE user_id = ?",
                    rs -> new NavigatorSavedSearch(
                            rs.getString("search_code"), rs.getString("filter"), rs.getInt("id")),
                    this.id);
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            this.savedSearches = new ArrayList<>();
        }
    }

    public void addSavedSearch(NavigatorSavedSearch search) {
        this.savedSearches.add(search);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_saved_searches (search_code, filter, user_id) VALUES (?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, search.getSearchCode());
            statement.setString(2, search.getFilter());
            statement.setInt(3, this.id);
            int affectedRows = statement.executeUpdate();

            if (affectedRows == 0) {
                throw new SQLException("Creating saved search failed, no rows affected.");
            }

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    search.setId(generatedKeys.getInt(1));
                } else {
                    throw new SQLException("Creating saved search failed, no ID found.");
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public void deleteSavedSearch(NavigatorSavedSearch search) {
        this.savedSearches.remove(search);

        try {
            SqlQueries.update("DELETE FROM users_saved_searches WHERE id = ?", search.getId());
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    private void loadMessengerCategories() {
        try {
            this.messengerCategories = SqlQueries.query(
                    "SELECT * FROM messenger_categories WHERE user_id = ?",
                    rs -> new MessengerCategory(rs.getString("name"), rs.getInt("user_id"), rs.getInt("id")),
                    this.id);
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            this.messengerCategories = new ArrayList<>();
        }
    }

    public void addMessengerCategory(MessengerCategory category) {
        this.messengerCategories.add(category);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO messenger_categories (name, user_id) VALUES (?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, category.getName());
            statement.setInt(2, this.id);
            int affectedRows = statement.executeUpdate();

            if (affectedRows == 0) {
                throw new SQLException("Creating messenger category failed, no rows affected.");
            }

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    category.setId(generatedKeys.getInt(1));
                } else {
                    throw new SQLException("Creating messenger category failed, no ID found.");
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public void deleteMessengerCategory(MessengerCategory category) {
        try {
            SqlQueries.update(
                    "UPDATE messenger_friendships SET category = 0 WHERE user_one_id = ? AND category = ?",
                    this.id,
                    category.getId());
            if (SqlQueries.update(
                            "DELETE FROM messenger_categories WHERE id = ? AND user_id = ?", category.getId(), this.id)
                    > 0) {
                this.messengerCategories.remove(category);
            }
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public MessengerCategory getMessengerCategory(int categoryId) {
        return this.messengerCategories.stream()
                .filter(category -> category.getId() == categoryId)
                .findFirst()
                .orElse(null);
    }

    public boolean renameMessengerCategory(MessengerCategory category, String name) {
        try {
            if (SqlQueries.update(
                            "UPDATE messenger_categories SET name = ? WHERE id = ? AND user_id = ?",
                            name,
                            category.getId(),
                            this.id)
                    <= 0) return false;
            category.setName(name);
            return true;
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }
    }

    public boolean moveMessengerFriendToCategory(int friendId, int categoryId) {
        try {
            return SqlQueries.update(
                            "UPDATE messenger_friendships SET category = ? WHERE user_one_id = ? AND user_two_id = ?",
                            categoryId,
                            this.id,
                            friendId)
                    > 0;
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }
    }

    public int getCurrencyAmount(int type) {
        synchronized (this.currencyLock) {
            return this.currencies.get(type);
        }
    }

    public Int2IntOpenHashMap getCurrencies() {
        // Return a snapshot under the lock: callers iterate this map, which would
        // otherwise corrupt during a concurrent addTo/put rehash.
        synchronized (this.currencyLock) {
            return new Int2IntOpenHashMap(this.currencies);
        }
    }

    public void addCurrencyAmount(int type, int amount) {
        // Legacy check-then-act entry point: never throw here, because the many
        // existing callers (staff commands, wired, chests, plugins) are not
        // structured to recover from a rejected mutation. Clamp into range and
        // log if a delta would have gone out of bounds. Paths that must reject an
        // out-of-range update use tryAddCurrencyAmount instead.
        synchronized (this.currencyLock) {
            int current = this.currencies.get(type);
            int updated = WalletBalanceMath.clampedBalance(current, amount);
            if ((long) Math.max(0, current) + amount != updated) {
                LOGGER.warn(
                        "Clamped out-of-range point balance for user {} (currency type {}): {} + {} -> {}",
                        this.id,
                        type,
                        current,
                        amount,
                        updated);
            }
            this.currencies.put(type, updated);
        }
        this.run();
    }

    public boolean tryAddCurrencyAmount(int type, int amount) {
        synchronized (this.currencyLock) {
            int current = this.currencies.get(type);
            try {
                this.currencies.put(type, WalletBalanceMath.checkedBalance(current, amount));
            } catch (IllegalArgumentException _) {
                return false;
            }
        }
        this.run();
        return true;
    }

    /**
     * Atomically debits the two currencies used by a catalog order. The
     * affordability check and both mutations share the wallet lock, so two
     * concurrent purchase paths cannot both spend the same balance.
     */
    public boolean tryDebitCatalogPayment(int credits, int pointsType, int points) {
        if (credits < 0 || points < 0) {
            return false;
        }

        synchronized (this.currencyLock) {
            int currentPoints = this.currencies.get(pointsType);
            if (this.credits < credits || currentPoints < points) {
                return false;
            }

            this.credits -= credits;
            this.currencies.put(pointsType, currentPoints - points);
        }

        this.run();
        return true;
    }

    /** Restores a catalog debit after delivery failed. */
    public void refundCatalogPayment(int credits, int pointsType, int points) {
        if (credits < 0 || points < 0) {
            throw new IllegalArgumentException("catalog refund cannot be negative");
        }

        synchronized (this.currencyLock) {
            this.credits = Math.addExact(this.credits, credits);
            this.currencies.put(pointsType, Math.addExact(this.currencies.get(pointsType), points));
        }

        this.run();
    }

    public void setCurrencyAmount(int type, int amount) {
        synchronized (this.currencyLock) {
            this.currencies.put(type, WalletBalanceMath.requireValidBalance(amount));
        }
        this.run();
    }

    public int getId() {
        return this.id;
    }

    public String getUsername() {
        return this.username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getMotto() {
        return this.motto;
    }

    public void setMotto(String motto) {
        this.motto = motto;
    }

    public int getInfostandBg() {
        return InfostandBg;
    }

    public void setInfostandBg(int infostandBg) {
        InfostandBg = infostandBg;
    }

    public int getInfostandStand() {
        return InfostandStand;
    }

    public void setInfostandStand(int infostandStand) {
        InfostandStand = infostandStand;
    }

    public int getInfostandOverlay() {
        return InfostandOverlay;
    }

    public void setInfostandOverlay(int infostandOverlay) {
        InfostandOverlay = infostandOverlay;
    }

    public int getInfostandCardBg() {
        return InfostandCardBg;
    }

    public void setInfostandCardBg(int infostandCardBg) {
        InfostandCardBg = infostandCardBg;
    }

    public int getInfostandBorder() {
        return InfostandBorder;
    }

    public void setInfostandBorder(int infostandBorder) {
        InfostandBorder = infostandBorder;
    }

    /** The banner across the top of the profile window, an id from the banner gallery (0 = none). */
    public int getProfileBanner() {
        return this.profileBanner;
    }

    public void setProfileBanner(int profileBanner) {
        this.profileBanner = profileBanner;
    }

    /** The accent colour of the profile window, an id from the accent palette (0 = the default). */
    public int getProfileAccent() {
        return this.profileAccent;
    }

    public void setProfileAccent(int profileAccent) {
        this.profileAccent = profileAccent;
    }

    /** How the avatar stands in the profile picture: its direction and its offset in the box. */
    public ProfileAvatarPose getProfileAvatarPose() {
        return this.profileAvatarPose;
    }

    public void setProfileAvatarPose(ProfileAvatarPose profileAvatarPose) {
        this.profileAvatarPose = profileAvatarPose == null ? ProfileAvatarPose.DEFAULT : profileAvatarPose;
    }

    public Rank getRank() {
        return this.rank;
    }

    public void setRank(Rank rank) {
        this.rank = rank;
    }

    public String getLook() {
        return this.look;
    }

    public void setLook(String look) {
        this.look = look;
    }

    public UserGender getGender() {
        return this.gender;
    }

    public void setGender(UserGender gender) {
        this.gender = gender;
    }

    public String getMail() {
        return this.mail;
    }

    public void setMail(String mail) {
        this.mail = mail;
    }

    /** Official EmailStatus.isVerified (612). */
    public boolean isMailVerified() {
        return this.mailVerified;
    }

    public void setMailVerified(boolean mailVerified) {
        this.mailVerified = mailVerified;
    }

    public String getSso() {
        return this.sso;
    }

    public void setSso(String sso) {
        this.sso = sso;
    }

    public String getIpRegister() {
        return this.ipRegister;
    }

    public void setIpRegister(String ipRegister) {
        this.ipRegister = ipRegister;
    }

    public String getIpLogin() {
        return this.ipLogin;
    }

    public void setIpLogin(String ipLogin) {
        this.ipLogin = ipLogin;
    }

    public int getAccountCreated() {
        return this.accountCreated;
    }

    public void setAccountCreated(int accountCreated) {
        this.accountCreated = accountCreated;
    }

    public boolean canBuy(CatalogItem item) {
        return this.getCredits() >= item.getCredits()
                && this.getCurrencyAmount(item.getPointsType()) >= item.getPoints();
    }

    public int getCredits() {
        synchronized (this.currencyLock) {
            return this.credits;
        }
    }

    public void setCredits(int credits) {
        synchronized (this.currencyLock) {
            this.credits = WalletBalanceMath.requireValidBalance(credits);
        }
        this.run();
    }

    public void addCredits(int credits) {
        // Legacy check-then-act entry point: never throw here (see
        // addCurrencyAmount). Clamp into range and log an out-of-range delta.
        // Paths that must reject an out-of-range update use tryAddCredits.
        synchronized (this.currencyLock) {
            int updated = WalletBalanceMath.clampedBalance(this.credits, credits);
            if ((long) Math.max(0, this.credits) + credits != updated) {
                LOGGER.warn(
                        "Clamped out-of-range credit balance for user {}: {} + {} -> {}",
                        this.id,
                        this.credits,
                        credits,
                        updated);
            }
            this.credits = updated;
        }
        this.run();
    }

    void applyPersistedCredits(int credits) {
        synchronized (this.currencyLock) {
            this.credits = WalletBalanceMath.requireValidBalance(credits);
        }
    }

    void applyPersistedCurrencyAmount(int type, int amount) {
        synchronized (this.currencyLock) {
            this.currencies.put(type, WalletBalanceMath.requireValidBalance(amount));
        }
    }

    Object ledgerMutationLock() {
        return this.ledgerMutationLock;
    }

    public boolean tryAddCredits(int credits) {
        synchronized (this.currencyLock) {
            try {
                this.credits = WalletBalanceMath.checkedBalance(this.credits, credits);
            } catch (IllegalArgumentException _) {
                return false;
            }
        }
        this.run();
        return true;
    }

    public int getPixels() {
        return this.getCurrencyAmount(0);
    }

    public void setPixels(int pixels) {
        this.setCurrencyAmount(0, pixels);
    }

    public void addPixels(int pixels) {
        this.addCurrencyAmount(0, pixels);
    }

    public int getLastOnline() {
        return this.lastOnline;
    }

    public void setLastOnline(int lastOnline) {
        this.lastOnline = lastOnline;
    }

    public int getHomeRoom() {
        return this.homeRoom;
    }

    public void setHomeRoom(int homeRoom) {
        this.homeRoom = homeRoom;
    }

    public boolean isOnline() {
        return this.online;
    }

    public void setOnline(boolean value) {
        this.online = value;
    }

    public int getLoadingRoom() {
        return this.loadingRoom;
    }

    public void setLoadingRoom(int loadingRoom) {
        this.loadingRoom = loadingRoom;
    }

    public Room getCurrentRoom() {
        return this.currentRoom;
    }

    public void setCurrentRoom(Room room) {
        this.currentRoom = room;
    }

    public String getRoomEntryMethod() {
        return this.roomEntryMethod;
    }

    public void setRoomEntryMethod(String roomEntryMethod) {
        this.roomEntryMethod = roomEntryMethod;
    }

    public int getRoomEntryTeleportId() {
        return this.roomEntryTeleportId;
    }

    public void setRoomEntryTeleportId(int roomEntryTeleportId) {
        this.roomEntryTeleportId = roomEntryTeleportId;
    }

    public synchronized void setPendingRoomEntry(PendingRoomEntry entry) {
        this.pendingRoomEntry = entry;
    }

    /** The arrival told for this room, if it is still fresh. Any pending arrival is cleared. */
    public synchronized PendingRoomEntry takePendingRoomEntry(int roomId, long now) {
        PendingRoomEntry entry = this.pendingRoomEntry;
        this.pendingRoomEntry = null;
        return (entry != null && entry.appliesTo(roomId, now)) ? entry : null;
    }

    /** Teleport to Room sent this user to that room: they arrive there still glowing. */
    public synchronized void setRoomForwardGlow(int roomId, long expiresAt) {
        this.roomForwardGlowRoomId = roomId;
        this.roomForwardGlowExpiresAt = expiresAt;
    }

    /** Whether the user enters this room glowing from Teleport to Room; read once. */
    public synchronized boolean takeRoomForwardGlow(int roomId, long now) {
        boolean glows = this.roomForwardGlowRoomId != 0
                && this.roomForwardGlowRoomId == roomId
                && now <= this.roomForwardGlowExpiresAt;
        this.roomForwardGlowRoomId = 0;
        this.roomForwardGlowExpiresAt = 0;
        return glows;
    }

    /** Admits one furni-driven room forward per interval for this user. */
    public synchronized boolean tryAcquireRoomForward(long now, long intervalMs) {
        if (this.lastRoomForwardAt != 0 && now - this.lastRoomForwardAt < intervalMs) {
            return false;
        }
        this.lastRoomForwardAt = now;
        return true;
    }

    public int getRoomQueueId() {
        return this.roomQueueId;
    }

    public void setRoomQueueId(int roomQueueId) {
        this.roomQueueId = roomQueueId;
    }

    public RideablePet getRiding() {
        return this.riding;
    }

    public void setRiding(RideablePet riding) {
        this.riding = riding;
    }

    public void dismountPet() {
        this.dismountPet(false);
    }

    public void dismountPet(boolean isRemoving) {
        if (this.getRiding() == null) return;

        RideablePet riding = this.getRiding();

        // Freed first: a rider who is no longer in the room (or in none) used to keep the pet taken for good.
        riding.setRider(null);
        riding.setTask(PetTasks.FREE);
        this.setRiding(null);

        Room room = this.getCurrentRoom();
        if (room == null) return;

        User user = room.getUser(this.getId());
        if (user == null) return;

        room.giveEffect(user, 0, -1);

        RoomUnit roomUnit = user.getRoomUnit();
        if (roomUnit == null) return;

        roomUnit.setZ(riding.getRoomUnit().getZ());
        roomUnit.setPreviousLocationZ(riding.getRoomUnit().getZ());
        roomUnit.stopWalking();
        if (riding.getRoomUnit() != null) {
            riding.getRoomUnit().setCanWalk(true);
            room.sendComposer(new RoomUserStatusComposer(riding.getRoomUnit()).compose());
        }
        room.sendComposer(new RoomUserStatusComposer(roomUnit).compose());
        List<RoomTile> availableTiles = isRemoving
                ? new ArrayList<>()
                : this.getCurrentRoom().getLayout().getWalkableTilesAround(roomUnit.getCurrentLocation());

        RoomTile tile = availableTiles.isEmpty() ? roomUnit.getCurrentLocation() : availableTiles.getFirst();
        roomUnit.setGoalLocation(tile);
        roomUnit.statusUpdate(true);
    }

    public Class<? extends Game> getCurrentGame() {
        return this.currentGame;
    }

    public void setCurrentGame(Class<? extends Game> currentGame) {
        this.currentGame = currentGame;
    }

    public boolean isInGame() {
        return this.currentGame != null;
    }

    public synchronized GamePlayer getGamePlayer() {
        return this.gamePlayer;
    }

    public synchronized void setGamePlayer(GamePlayer gamePlayer) {
        this.gamePlayer = gamePlayer;
    }

    public int getPhotoRoomId() {
        return this.photoRoomId;
    }

    public void setPhotoRoomId(int roomId) {
        this.photoRoomId = roomId;
    }

    public int getPhotoTimestamp() {
        return this.photoTimestamp;
    }

    public void setPhotoTimestamp(int photoTimestamp) {
        this.photoTimestamp = photoTimestamp;
    }

    public String getPhotoURL() {
        return this.photoURL;
    }

    public void setPhotoURL(String photoURL) {
        this.photoURL = photoURL;
    }

    public String getPhotoJSON() {
        return this.photoJSON;
    }

    public void setPhotoJSON(String photoJSON) {
        this.photoJSON = photoJSON;
    }

    /**
     * Marks the photo taken at {@code timestamp} as being bought. Returns false while a purchase of that photo is
     * running, so a second packet racing the first buys nothing.
     */
    public synchronized boolean claimPhotoPurchase(int timestamp) {
        if (timestamp <= 0 || this.purchasedPhotoTimestamp == timestamp) return false;

        this.purchasedPhotoTimestamp = timestamp;
        return true;
    }

    /** Undoes {@link #claimPhotoPurchase(int)} once the purchase is done, so another copy can be bought. */
    public synchronized void releasePhotoPurchase(int timestamp) {
        if (this.purchasedPhotoTimestamp == timestamp) this.purchasedPhotoTimestamp = 0;
    }

    public synchronized int getWebPublishTimestamp() {
        return this.webPublishTimestamp;
    }

    public synchronized void setWebPublishTimestamp(int webPublishTimestamp) {
        this.webPublishTimestamp = webPublishTimestamp;
    }

    /**
     * Takes the web publish slot at {@code now} when the last publish is at least {@code delay}
     * seconds old. Returns the previous publish time, for {@link #releaseWebPublish(int, int)}, or -1
     * when the slot is still taken.
     */
    public synchronized int claimWebPublish(int now, int delay) {
        int previous = this.webPublishTimestamp;
        if (now - previous < delay) return -1;

        this.webPublishTimestamp = now;
        return previous;
    }

    /** Gives back a publish slot taken at {@code now} that did not end in a publish. */
    public synchronized void releaseWebPublish(int now, int previous) {
        if (this.webPublishTimestamp == now) this.webPublishTimestamp = previous;
    }

    public String getMachineID() {
        return this.machineID;
    }

    public void setMachineID(String machineID) {
        this.machineID = machineID;
    }

    public List<NavigatorSavedSearch> getSavedSearches() {
        return this.savedSearches;
    }

    public List<MessengerCategory> getMessengerCategories() {
        return this.messengerCategories;
    }

    @Override
    public void run() {
        try {
            SqlQueries.update(
                    // No `rank`: it is written where it changes (UserManager.setRank), so a rank set in the
                    // database (a CMS) while the user is online is not overwritten by this save.
                    "UPDATE users SET motto = ?, online = ?, look = ?, gender = ?, last_login = ?, last_online = ?, home_room = ?, ip_current = ?, machine_id = ?, username = ?, background_id = ?, background_stand_id = ?, background_overlay_id = ?, background_card_id = ?, background_border_id = ?, profile_banner_id = ?, profile_accent_id = ?, profile_avatar_direction = ?, profile_avatar_offset_x = ?, profile_avatar_offset_y = ? WHERE id = ?",
                    this.motto,
                    this.online ? "1" : "0",
                    this.look,
                    this.gender.name(),
                    Emulator.getIntUnixTimestamp(),
                    this.lastOnline,
                    this.homeRoom,
                    this.ipLogin,
                    this.machineID,
                    this.username,
                    this.InfostandBg,
                    this.InfostandStand,
                    this.InfostandOverlay,
                    this.InfostandCardBg,
                    this.InfostandBorder,
                    this.profileBanner,
                    this.profileAccent,
                    this.profileAvatarPose.direction(),
                    this.profileAvatarPose.offsetX(),
                    this.profileAvatarPose.offsetY(),
                    this.id);
        } catch (SqlQueries.DataAccessException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public int getBonusRarePoints() {
        return this.getCurrencyAmount(Emulator.getConfig().getInt("hotelview.promotional.points.type"));
    }

    public UserStats getUserStats() {
        User user = Emulator.getGameEnvironment().getUserManager().getUser(this.getId());
        if (user != null) {
            return user.getUserStats();
        }

        return UserStats.load(this);
    }
}
