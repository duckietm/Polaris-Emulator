package polaris.hotel.users.inventory;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.users.User;
import polaris.messages.outgoing.inventory.EffectsListAddComposer;
import polaris.messages.outgoing.inventory.EffectsListEffectEnableComposer;
import polaris.messages.outgoing.inventory.EffectsListRemoveComposer;

public class EffectsComponent {
    private static final Logger LOGGER = LoggerFactory.getLogger(EffectsComponent.class);

    public final Int2ObjectMap<UserEffect> effects = new Int2ObjectOpenHashMap<>();
    public final User user;
    public int activatedEffect = 0;

    /**
     * The effect put on by the enable command. It is not owned, so nothing else remembers it; it is
     * kept for the session so the avatar still wears it in the next room. 0 when there is none.
     */
    private volatile int commandEffect = 0;

    private volatile int lastExpiryCheck = 0;

    public EffectsComponent(User user) {
        this.user = user;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT * FROM users_effects WHERE user_id = ?")) {
            statement.setInt(1, user.getUserInfo().getId());
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    this.effects.put(set.getInt("effect"), new UserEffect(set));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
        this.expireFinishedEffects(now());

        if (user.getUserInfo().getRank().getRoomEffect() > 0)
            this.createRankEffect(user.getUserInfo().getRank().getRoomEffect());
    }

    private static int now() {
        return Emulator.getIntUnixTimestamp();
    }

    public UserEffect createEffect(int effectId) {
        return createEffect(effectId, 86400);
    }

    public UserEffect createEffect(int effectId, int duration) {
        UserEffect effect;
        synchronized (this.effects) {
            if (this.effects.containsKey(effectId)) {
                effect = this.effects.get(effectId);

                if (duration <= 0) {
                    // A permanent copy replaces the timed ones.
                    effect.duration = 0;
                } else if (effect.total <= 99) {
                    effect.total++;
                }
            } else {
                effect = new UserEffect(effectId, this.user.getUserInfo().getId());
                effect.duration = duration;
                effect.insert();
            }

            this.addEffect(effect);
        }

        return effect;
    }

    public static UserEffect persistEffect(Connection connection, int userId, int effectId, int duration)
            throws SQLException {
        // duration 0 means permanent: a timed copy bought afterwards must add to the
        // stack without turning the permanent effect into a 24-hour one, which is what
        // a plain VALUES(duration) did.
        String upsert = "INSERT INTO users_effects (user_id, effect, total, duration) VALUES (?, ?, 1, ?) "
                + "ON DUPLICATE KEY UPDATE total = LEAST(total + 1, 100), "
                + "duration = IF(duration = 0, 0, VALUES(duration))";
        try (PreparedStatement statement = connection.prepareStatement(upsert)) {
            statement.setInt(1, userId);
            statement.setInt(2, effectId);
            statement.setInt(3, duration);
            statement.executeUpdate();
        }
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT * FROM users_effects WHERE user_id = ? AND effect = ? LIMIT 1")) {
            statement.setInt(1, userId);
            statement.setInt(2, effectId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Unable to load persisted effect " + effectId);
                return new UserEffect(result);
            }
        }
    }

    public void publishEffect(UserEffect effect) {
        synchronized (this.effects) {
            this.addEffect(effect);
        }
    }

    public UserEffect createRankEffect(int effectId) {
        UserEffect rankEffect = new UserEffect(effectId, user.getUserInfo().getId());
        rankEffect.duration = 0;
        rankEffect.isRankEnable = true;
        rankEffect.activationTimestamp = now();
        rankEffect.enabled = true;
        this.effects.put(effectId, rankEffect);
        this.activatedEffect = effectId; // enabled by default
        return rankEffect;
    }

    /** Owned as a permanent effect (rank effects excluded). */
    public boolean ownsPermanently(int effectId) {
        synchronized (this.effects) {
            UserEffect effect = this.effects.get(effectId);

            return effect != null && !effect.isRankEnable && effect.duration <= 0;
        }
    }

    /**
     * Shows an effect row written to the database while the user is online (an RCON grant). An effect already loaded
     * takes the row's stack and duration and keeps its activation, so the copies are not lost when the open inventory
     * writes it back at logout. A rank effect is left as it is: the row loads at the next login.
     */
    public void publishPersistedEffect(UserEffect persisted) {
        synchronized (this.effects) {
            UserEffect loaded = this.effects.get(persisted.effect);
            if (loaded == null) {
                this.addEffect(persisted);
                return;
            }
            if (loaded.isRankEnable) {
                return;
            }

            loaded.total = persisted.total;
            loaded.duration = persisted.duration;
            this.addEffect(loaded);
        }
    }

    public void addEffect(UserEffect effect) {
        this.effects.put(effect.effect, effect);

        // A user without a client (logging out) still keeps the effect; the list is sent at the next login.
        if (this.user.getClient() != null) {
            this.user.getClient().sendResponse(new EffectsListAddComposer(effect));
        }
    }

    public void dispose() {
        synchronized (this.effects) {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "UPDATE users_effects SET duration = ?, activation_timestamp = ?, total = ? WHERE user_id = ? AND effect = ?")) {
                for (UserEffect effect : this.effects.values()) {
                    if (!effect.isRankEnable) {
                        try {
                            statement.setInt(1, effect.duration);
                            statement.setInt(2, effect.activationTimestamp);
                            statement.setInt(3, effect.total);
                            statement.setInt(4, effect.userId);
                            statement.setInt(5, effect.effect);
                            statement.addBatch();
                        } catch (SQLException e) {
                            LOGGER.error("Caught SQL exception", e);
                        }
                    }
                }

                statement.executeBatch();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }

            this.effects.clear();
        }
    }

    public boolean ownsEffect(int effectId) {
        return this.effects.containsKey(effectId);
    }

    /**
     * Ends every timed effect whose time is over: one copy leaves the stack and the client is told, as the official
     * server does the moment it happens. The clock of an effect also runs while another one is worn.
     */
    public void expireFinishedEffects(int now) {
        if (now == this.lastExpiryCheck) return;
        this.lastExpiryCheck = now;

        List<UserEffect> expired = new ArrayList<>();
        synchronized (this.effects) {
            for (UserEffect effect : this.effects.values()) {
                if (effect.duration > 0
                        && effect.isActivated()
                        && (long) effect.activationTimestamp + effect.duration <= now) {
                    expired.add(effect);
                }
            }

            for (UserEffect effect : expired) {
                effect.activationTimestamp = -1;
                effect.total--;
                if (this.activatedEffect == effect.effect) this.activatedEffect = 0;
                if (effect.total <= 0) {
                    this.effects.remove(effect.effect);
                    WiredPlatform.threading().runPersistence(effect::delete);
                }
            }
        }

        if (expired.isEmpty() || this.user.getClient() == null) return;
        for (UserEffect effect : expired) {
            this.user.getClient().sendResponse(new EffectsListRemoveComposer(effect));
        }
    }

    public void activateEffect(int effectId) {
        this.expireFinishedEffects(now());

        UserEffect effect = this.effects.get(effectId);

        if (effect != null) {
            if (effect.isRemaining()) {
                // A running timer keeps its start: restarting it on every activate made a timed effect last forever.
                if (!effect.isActivated()) effect.activationTimestamp = now();
            } else {
                this.user.getClient().sendResponse(new EffectsListRemoveComposer(effect));
            }
        }
    }

    public int getCommandEffect() {
        return this.commandEffect;
    }

    public void setCommandEffect(int effectId) {
        this.commandEffect = Math.max(0, effectId);
    }

    /** The effect an avatar walks into a room with: the commanded one first, else the worn owned one. */
    public int entryEffect() {
        this.expireFinishedEffects(now());

        return entryEffect(this.commandEffect, this.activatedEffect);
    }

    /** How long the {@link #entryEffect()} still lasts, in seconds; -1 when it does not run out. */
    public int entryEffectDuration() {
        if (this.commandEffect > 0) return -1;

        UserEffect worn = this.effects.get(this.activatedEffect);
        return worn == null || worn.duration <= 0 ? -1 : worn.remainingTime();
    }

    static int entryEffect(int commandEffect, int activatedEffect) {
        return commandEffect > 0 ? commandEffect : activatedEffect;
    }

    public void enableEffect(int effectId) {
        this.expireFinishedEffects(now());

        UserEffect effect = this.effects.get(effectId);

        if (effect != null) {
            // An expired timed effect is not worn: isRemaining also moves on to the next one of a stack.
            if (!effect.isRemaining()) {
                this.user.getClient().sendResponse(new EffectsListRemoveComposer(effect));
                return;
            }

            if (!effect.isActivated()) {
                this.activateEffect(effect.effect);
            }

            this.activatedEffect = effectId;
            this.commandEffect = 0;

            if (this.user.getUserInfo().getCurrentRoom() != null) {
                this.user.getUserInfo().getCurrentRoom().giveEffect(this.user, effectId, effect.remainingTime());
            }

            this.user.getClient().sendResponse(new EffectsListEffectEnableComposer(effect));
        }
    }

    public boolean hasActivatedEffect(int effectId) {
        UserEffect effect = this.effects.get(effectId);

        if (effect != null) {
            return effect.isActivated();
        }

        return false;
    }

    public static class UserEffect {
        public int effect;
        public int userId;
        public int duration = 86400;
        public int activationTimestamp = -1;
        public int total = 1;
        public boolean enabled = false;
        public boolean isRankEnable = false;

        public UserEffect(ResultSet set) throws SQLException {
            this.effect = set.getInt("effect");
            this.userId = set.getInt("user_id");
            this.duration = set.getInt("duration");
            this.activationTimestamp = set.getInt("activation_timestamp");
            this.total = set.getInt("total");
        }

        public UserEffect(int effect, int userId) {
            this.effect = effect;
            this.userId = userId;
        }

        public boolean isActivated() {
            return this.activationTimestamp >= 0;
        }

        public boolean isRemaining() {
            if (this.duration <= 0) return true;

            if (this.total > 0) {
                if (this.activationTimestamp >= 0) {
                    if (now() - this.activationTimestamp >= this.duration) {
                        this.activationTimestamp = -1;
                        this.total--;
                    }
                }
            }

            return this.total > 0;
        }

        public int remainingTime() {
            if (this.duration <= 0) // permanant
            return Integer.MAX_VALUE;

            if (this.activationTimestamp < 0) return this.duration;

            return Math.max(0, this.activationTimestamp + this.duration - now());
        }

        public void insert() {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO users_effects (user_id, effect, total, duration) VALUES (?, ?, ?, ?)")) {
                statement.setInt(1, this.userId);
                statement.setInt(2, this.effect);
                statement.setInt(3, this.total);
                statement.setInt(4, this.duration);
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }

        public void delete() {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement =
                            connection.prepareStatement("DELETE FROM users_effects WHERE user_id = ? AND effect = ?")) {
                statement.setInt(1, this.userId);
                statement.setInt(2, this.effect);
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }
    }
}
