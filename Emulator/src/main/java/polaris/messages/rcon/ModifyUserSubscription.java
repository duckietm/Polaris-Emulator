package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.subscriptions.Subscription;

public class ModifyUserSubscription extends RCONMessage<ModifyUserSubscription.JSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(ModifyUserSubscription.class);
    static final int DEFAULT_MAX_DURATION_SECONDS = 31_536_000;

    public ModifyUserSubscription() {
        super(ModifyUserSubscription.JSON.class);
    }

    @Override
    public void handle(Gson gson, JSON json) {
        try {

            if (json.user_id <= 0) {
                this.status = RCONMessage.USER_NOT_FOUND;
                this.message = "User not found";
                return;
            }

            if (!Emulator.getGameEnvironment().getSubscriptionManager().types.containsKey(json.type)) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "%subscription% is not a valid subscription type".replace("%subscription%", json.type);
                return;
            }

            UserInfo user = Emulator.getGameEnvironment().getUserManager().getUserInfo(json.user_id);

            if (user == null) {
                this.status = RCONMessage.USER_NOT_FOUND;
                this.message = "User not found";
                return;
            }

            int maxDuration = parseMaxDuration(Emulator.getConfig()
                    .getValue("rcon.subscription.max_duration_seconds", String.valueOf(DEFAULT_MAX_DURATION_SECONDS)));
            if (json.action.equalsIgnoreCase("add")
                    || json.action.equalsIgnoreCase("+")
                    || json.action.equalsIgnoreCase("a")) {
                if (!isValidDuration(json.duration, maxDuration)) {
                    this.status = RCONMessage.STATUS_ERROR;
                    this.message = "duration must be between 1 and " + maxDuration + " seconds";
                    return;
                }

                // Null when nothing was added (a database failure, or a plugin cancelled it): never answer success.
                if (user.getUserStats().createSubscription(json.type, json.duration) == null) {
                    this.status = RCONMessage.SYSTEM_ERROR;
                    this.message = "failed to add subscription";
                    return;
                }
                this.status = RCONMessage.STATUS_OK;
                this.message = "Successfully added %time% seconds to %subscription% on %user%"
                        .replace("%time%", json.duration + "")
                        .replace("%user%", user.getUsername())
                        .replace("%subscription%", json.type);
            } else if (json.action.equalsIgnoreCase("remove")
                    || json.action.equalsIgnoreCase("-")
                    || json.action.equalsIgnoreCase("r")) {
                if (json.duration != -1 && !isValidDuration(json.duration, maxDuration)) {
                    this.status = RCONMessage.STATUS_ERROR;
                    this.message =
                            "duration must be between 1 and " + maxDuration + " seconds, or -1 to remove all time";
                    return;
                }
                Subscription s = user.getUserStats().removeSubscription(json.type, json.duration);

                if (s == null) {
                    this.status = RCONMessage.STATUS_ERROR;
                    this.message = "%user% does not have the %subscription% subscription"
                            .replace("%user%", user.getUsername())
                            .replace("%subscription%", json.type);
                    return;
                }

                if (json.duration != -1) {
                    this.status = RCONMessage.STATUS_OK;
                    this.message = "Successfully removed %time% seconds from %subscription% on %user%"
                            .replace("%time%", json.duration + "")
                            .replace("%user%", user.getUsername())
                            .replace("%subscription%", json.type);
                } else {
                    this.status = RCONMessage.STATUS_OK;
                    this.message = "Successfully removed %subscription% sub from %user%"
                            .replace("%user%", user.getUsername())
                            .replace("%subscription%", json.type);
                }
            } else {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "Invalid action specified. Must be add, +, remove or -";
            }
        } catch (Exception e) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "Exception occurred";
            LOGGER.error("Exception occurred", e);
        }
    }

    static boolean isValidDuration(int duration, int maxDuration) {
        return duration >= 1 && duration <= maxDuration;
    }

    static int parseMaxDuration(String configured) {
        try {
            int parsed = Integer.parseInt(configured);
            if (parsed > 0) {
                return parsed;
            }
        } catch (NumberFormatException _) {
        }

        return DEFAULT_MAX_DURATION_SECONDS;
    }

    static class JSON {

        @Positive(message = "invalid user")
        public int user_id;

        @NotBlank(message = "invalid subscription type")
        @Size(max = 64, message = "invalid subscription type")
        @Pattern(regexp = "[A-Za-z0-9_]+", message = "invalid subscription type")
        public String type = ""; // Subscription type e.g. CLUB

        @NotBlank(message = "invalid action")
        @Size(max = 16, message = "invalid action")
        @Pattern(regexp = "(?i)^(add|remove|a|r|\\+|-)$", message = "invalid action")
        public String action = ""; // Can be add or remove

        public int duration = -1; // Time to add/remove in seconds. -1 means remove subscription entirely
    }
}
