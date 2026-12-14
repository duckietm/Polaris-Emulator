package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.UserPrefix;
import polaris.hotel.users.customization.UserCustomizationPurchaseService;
import polaris.hotel.users.customization.UserCustomizationPurchaseService.PurchaseResult;
import polaris.hotel.users.customization.UserCustomizationRepository;
import polaris.hotel.users.inventory.PrefixesComponent;
import polaris.messages.outgoing.inventory.prefixes.PrefixReceivedComposer;
import polaris.messages.outgoing.inventory.prefixes.UserPrefixesComposer;

/**
 * Gives a user a prefix from the prefix shop (custom_prefixes_catalog), online or offline (a CMS reward): the row the
 * shop writes, not worn and not charged. The shop's rules apply: only enabled offers without a reserved word
 * (custom_prefix_blacklist), once per user, within the prefix limit (custom_prefix_settings.max_prefixes). There is
 * no rank check, as for a prefix staff hand out. Free-text prefixes are not given: in the hotel those are the user's
 * own paid design.
 */
public class GivePrefix extends RCONMessage<GivePrefix.GivePrefixJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GivePrefix.class);

    public GivePrefix() {
        super(GivePrefixJSON.class);
    }

    @Override
    public void handle(Gson gson, GivePrefixJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        UserManager userManager = Emulator.getGameEnvironment().getUserManager();
        User user = userManager.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }
        int userId = info.getId();

        PrefixesComponent prefixes = user != null ? user.getInventory().getPrefixesComponent() : null;
        UserCustomizationRepository repository = prefixes != null
                ? prefixes.repository()
                : new UserCustomizationRepository(Emulator.getDatabase().getDataSource());
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        PurchaseResult result;
        try {
            if (prefixes != null) {
                // Locked as the shop locks it: the ownership and limit checks and the insert would otherwise race.
                synchronized (prefixes) {
                    result = service.grantCatalogPrefix(
                            userId,
                            json.prefix_id,
                            prefixes.getPrefixByCatalogId(json.prefix_id) != null,
                            prefixes.getPrefixes().size());
                    if (result.status() == UserCustomizationPurchaseService.Status.SUCCESS) {
                        repository.insertPrefix(result.prefix());
                        prefixes.addPrefix(result.prefix());
                    }
                }
            } else {
                result = service.grantCatalogPrefix(
                        userId,
                        json.prefix_id,
                        repository.ownsCatalogPrefix(userId, json.prefix_id),
                        repository.countPrefixes(userId));
                if (result.status() == UserCustomizationPurchaseService.Status.SUCCESS) {
                    repository.insertPrefix(result.prefix());
                }
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a prefix over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give prefix";
            return;
        }

        String refusal = refusal(result.status());
        if (refusal != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = refusal;
            return;
        }
        UserPrefix prefix = result.prefix();

        // Looked up again: a user who logged in meanwhile may have loaded their prefixes before the row was written.
        User online = user != null ? user : userManager.getUser(userId);
        if (online == null) {
            this.message = "offline";
            return;
        }
        if (prefixes == null) {
            PrefixesComponent loaded = online.getInventory().getPrefixesComponent();
            synchronized (loaded) {
                if (loaded.getPrefix(prefix.getId()) == null) {
                    loaded.addPrefix(prefix);
                }
            }
        }
        // The packets staff's :giveprefix sends: the new prefix, then the list.
        if (online.getClient() != null) {
            online.getClient().sendResponse(new PrefixReceivedComposer(prefix));
            online.getClient().sendResponse(new UserPrefixesComposer(online));
        }
        this.message = "";
    }

    /** The answer for a grant the prefix shop's rules refused, or null when it was given. */
    static String refusal(UserCustomizationPurchaseService.Status status) {
        return switch (status) {
            case SUCCESS -> null;
            case REFRESH -> "prefix already owned";
            case UNAVAILABLE -> "prefix not available";
            case FAILURE -> "prefix limit reached";
        };
    }

    /** Why the payload is refused, or null when it may be given (the shop prefix is looked up later). */
    static String check(GivePrefixJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return json.prefix_id > 0 ? null : "invalid prefix";
    }

    static class GivePrefixJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The shop prefix to give (custom_prefixes_catalog.id); it must be enabled and not reserved. */
        @Positive(message = "invalid prefix")
        public int prefix_id = -1;
    }
}
