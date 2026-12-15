package polaris.hotel.items.interactions.wired.effects;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import polaris.Emulator;
import polaris.WiredCompatibilityDiagnostics;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomChatMessageBubbles;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.WiredGiveRewardItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;
import polaris.messages.outgoing.generic.alerts.UpdateFailedComposer;

public class WiredEffectGiveReward extends InteractionWiredEffect {
    public static final int LIMIT_ONCE = 0;
    public static final int LIMIT_N_DAY = 1;
    public static final int LIMIT_N_HOURS = 2;
    public static final int LIMIT_N_MINUTES = 3;

    public static final WiredEffectType type = WiredEffectType.GIVE_REWARD;

    public int limit;
    public int limitationInterval;
    public AtomicInteger given = new AtomicInteger(0);
    public int rewardTime;
    public boolean uniqueRewards;
    public List<WiredGiveRewardItem> rewardItems = new CopyOnWriteArrayList<>();
    public int userSource = WiredSourceUtil.SOURCE_TRIGGER;

    public WiredEffectGiveReward(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectGiveReward(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();

        for (RoomUnit roomUnit : WiredSourceUtil.resolveUsers(ctx, this.userSource)) {
            User user = room.getUser(roomUnit);
            if (user != null) {
                WiredManager.getReward(user, this);
            }
        }
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public String getWiredData() {
        ArrayList<WiredGiveRewardItem> rewards = new ArrayList<>(this.rewardItems);
        return WiredManager.getGson()
                .toJson(new JsonData(
                        this.limit,
                        this.given.get(),
                        this.rewardTime,
                        this.uniqueRewards,
                        this.limitationInterval,
                        rewards,
                        this.getDelay(),
                        this.userSource));
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        String wiredData = set.getString("wired_data");

        if (wiredData.startsWith("{")) {
            JsonData data = WiredManager.getGson().fromJson(wiredData, JsonData.class);
            this.setDelay(data.delay);
            this.limit = data.limit;
            this.given.set(data.given);
            this.rewardTime = data.reward_time;
            this.uniqueRewards = data.unique_rewards;
            this.limitationInterval = data.limit_interval;
            this.rewardItems.clear();
            if (data.rewards != null) {
                this.rewardItems.addAll(data.rewards);
            }
            this.userSource = data.userSource;
        } else {
            String[] data = wiredData.split(":");
            // The legacy row reads six fixed fields before the optional reward list.
            if (data.length >= 6) {
                this.limit = Integer.parseInt(data[0]);
                this.given.set(Integer.parseInt(data[1]));
                this.rewardTime = Integer.parseInt(data[2]);
                this.uniqueRewards = data[3].equals("1");
                this.limitationInterval = Integer.parseInt(data[4]);
                this.setDelay(Integer.parseInt(data[5]));

                if (data.length > 6) {
                    if (!data[6].equalsIgnoreCase("\t")) {
                        String[] items = data[6].split(";");

                        this.rewardItems.clear();

                        for (String s : items) {
                            try {
                                this.rewardItems.add(new WiredGiveRewardItem(s));
                            } catch (Exception e) {
                                WiredCompatibilityDiagnostics.record(
                                        WiredCompatibilityDiagnostics.FailurePoint.EFFECT_GIVE_REWARD_ROW,
                                        this.getRoomId(),
                                        this.getId(),
                                        e);
                            }
                        }
                    }
                }

                this.needsUpdate(true);
                this.userSource = WiredSourceUtil.SOURCE_TRIGGER;
            }
        }
    }

    @Override
    public void onPickUp() {
        this.limit = 0;
        this.limitationInterval = 0;
        this.given.set(0);
        this.rewardTime = 0;
        this.uniqueRewards = false;
        this.rewardItems.clear();
        this.userSource = WiredSourceUtil.SOURCE_TRIGGER;
        this.setDelay(0);
    }

    @Override
    public WiredEffectType getType() {
        return type;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        message.appendInt(this.rewardItems.size());
        message.appendInt(0);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        StringBuilder s = new StringBuilder();

        for (WiredGiveRewardItem item : this.rewardItems) {
            s.append(item.wiredString()).append(";");
        }
        message.appendString(s.toString());
        message.appendInt(4);
        message.appendInt(this.rewardTime);
        message.appendInt(this.uniqueRewards);
        message.appendInt(this.limit);
        message.appendInt(this.limitationInterval);
        message.appendInt(this.limit > 0);
        message.appendInt(this.getType().code);
        message.appendInt(this.getDelay());

        if (this.requiresTriggeringUser()) {
            List<Integer> invalidTriggers = new ArrayList<>();
            for (InteractionWiredTrigger object : room.getRoomSpecialTypes().getTriggers(this.getX(), this.getY())) {
                if (!object.isTriggeredByRoomUnit()) {
                    invalidTriggers.add(object.getBaseItem().getSpriteId());
                }
            }
            message.appendInt(invalidTriggers.size());
            for (Integer i : invalidTriggers) {
                message.appendInt(i);
            }
        } else {
            message.appendInt(0);
        }
    }

    private static List<String> rewardContent(List<WiredGiveRewardItem> items) {
        List<String> content = new ArrayList<>(items.size());

        for (WiredGiveRewardItem item : items) content.add(item.wiredString());

        return content;
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        if (gameClient.getUser().hasPermission(Permission.ACC_SUPERWIRED)) {
            // Official layout: [interval, unique, limit, n]; the user source is the official slot.
            if (settings.getIntParams().length < 4) throw new WiredSaveException("Invalid data");
            // Everything is read and checked before the box changes: a bad reward row used to leave the box with the
            // new interval and limit, the given counter at zero and an empty reward list.
            int newRewardTime = settings.getIntParams()[0];
            boolean newUniqueRewards = settings.getIntParams()[1] == 1;
            int newLimit = settings.getIntParams()[2];
            int newLimitationInterval = Math.max(1, settings.getIntParams()[3]);
            int newUserSource = settings.userSource(0, WiredSourceUtil.SOURCE_TRIGGER);

            String data = settings.getStringParam();

            String[] items = data.split(";");

            List<WiredGiveRewardItem> newRewardItems = new ArrayList<>();

            int i = 1;
            for (String s : items) {
                String[] d = s.split(",", -1);

                if (d.length == 3) {
                    if (!(d[1].contains(":") || d[1].contains(";"))) {
                        try {
                            newRewardItems.add(new WiredGiveRewardItem(
                                    i, d[0].equalsIgnoreCase("0"), d[1], Integer.parseInt(d[2].trim())));
                            // Each row its own id: the unique-reward check and wired_rewards_given tell rows apart by
                            // it, and with every row id 1 the first claim marked them all as given.
                            i++;
                            continue;
                        } catch (IllegalArgumentException ignored) {
                            WiredCompatibilityDiagnostics.record(
                                    WiredCompatibilityDiagnostics.FailurePoint.EFFECT_GIVE_REWARD_ROW,
                                    this.getRoomId(),
                                    this.getId(),
                                    ignored);
                        }
                    }
                }

                gameClient.sendResponse(
                        new UpdateFailedComposer(Emulator.getTexts().getValue("alert.superwired.invalid")));
                return false;
            }

            // The rewards already given count against the limit unless the limit or the rewards themselves change:
            // saving the box with nothing changed used to hand everything out again.
            // The rows are compared by content, not id: a box saved before every row had its own id keeps its count.
            boolean rewardsChanged =
                    newLimit != this.limit || !rewardContent(newRewardItems).equals(rewardContent(this.rewardItems));

            this.rewardTime = newRewardTime;
            this.uniqueRewards = newUniqueRewards;
            this.limit = newLimit;
            this.limitationInterval = newLimitationInterval;
            this.userSource = newUserSource;
            this.rewardItems.clear();
            this.rewardItems.addAll(newRewardItems);

            this.setDelay(settings.getDelay());

            if (!rewardsChanged) return true;

            this.given.set(0);
            WiredManager.dropRewards(this.getId());
            return true;
        }

        gameClient.getUser().whisper("U cannot do this.", RoomChatMessageBubbles.ALERT);
        return false;
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.userSource == WiredSourceUtil.SOURCE_TRIGGER;
    }

    @Override
    protected long requiredCooldown() {
        return COOLDOWN_NONE;
    }

    static class JsonData {
        int limit;
        int given;
        int reward_time;
        boolean unique_rewards;
        int limit_interval;
        List<WiredGiveRewardItem> rewards;
        int delay;
        int userSource;

        public JsonData(
                int limit,
                int given,
                int reward_time,
                boolean unique_rewards,
                int limit_interval,
                List<WiredGiveRewardItem> rewards,
                int delay,
                int userSource) {
            this.limit = limit;
            this.given = given;
            this.reward_time = reward_time;
            this.unique_rewards = unique_rewards;
            this.limit_interval = limit_interval;
            this.rewards = rewards;
            this.delay = delay;
            this.userSource = userSource;
        }
    }

    // Getters and Setters

    public int getLimit() {
        return this.limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }

    public int getLimitationInterval() {
        return this.limitationInterval;
    }

    public void setLimitationInterval(int limitationInterval) {
        this.limitationInterval = limitationInterval;
    }

    public int getGiven() {
        return this.given.get();
    }

    public void setGiven(int given) {
        this.given.set(given);
    }

    public void incrementGiven() {
        this.given.incrementAndGet();
        // The count is part of the saved wired data: without this a restart forgets rewards already given.
        this.needsUpdate(true);
    }

    public int getRewardTime() {
        return this.rewardTime;
    }

    public void setRewardTime(int rewardTime) {
        this.rewardTime = rewardTime;
    }

    public boolean isUniqueRewards() {
        return this.uniqueRewards;
    }

    public void setUniqueRewards(boolean uniqueRewards) {
        this.uniqueRewards = uniqueRewards;
    }

    public List<WiredGiveRewardItem> getRewardItems() {
        return this.rewardItems;
    }

    public void setRewardItems(List<WiredGiveRewardItem> rewardItems) {
        this.rewardItems = rewardItems;
    }
}
