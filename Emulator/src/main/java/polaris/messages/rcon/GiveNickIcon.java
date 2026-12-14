package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.database.Database;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.UserNickIcon;
import polaris.hotel.users.customization.UserCustomizationRepository;
import polaris.hotel.users.customization.UserCustomizationRepository.NickIconOffer;
import polaris.hotel.users.inventory.NickIconsComponent;
import polaris.messages.outgoing.inventory.nickicons.UserNickIconsComposer;

/**
 * Gives a nickname icon from {@code custom_nick_icons_catalog} to a user, online or offline (a CMS reward), as buying
 * it in game leaves it: owned and not yet worn, at no cost. An online user's icon list is refreshed with the same
 * composer the shop sends. An unknown or disabled icon, or one the user already owns, is refused.
 */
public class GiveNickIcon extends RCONMessage<GiveNickIcon.GiveNickIconJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveNickIcon.class);

    /** The icon keys the shop accepts (PurchaseNickIconEvent), after lower-casing and dropping ".gif". */
    private static final Pattern ICON_KEY = Pattern.compile("^[a-z0-9_-]{1,50}$");

    public GiveNickIcon() {
        super(GiveNickIconJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveNickIconJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }
        String iconKey = normalizeIconKey(json.icon_key);

        Database database = Emulator.getDatabase();
        UserCustomizationRepository repository = new UserCustomizationRepository(database.getDataSource());
        UserManager userManager = Emulator.getGameEnvironment().getUserManager();

        User user = userManager.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        int nickIconId;
        try {
            NickIconOffer offer = repository.findNickIcon(iconKey).orElse(null);
            if (offer == null) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "unknown nick icon";
                return;
            }
            if (!offer.enabled()) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "nick icon is disabled";
                return;
            }
            if (repository.ownsNickIcon(info.getId(), iconKey)) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "nick icon already owned";
                return;
            }
            nickIconId = repository.insertNickIcon(info.getId(), iconKey);
        } catch (SQLIntegrityConstraintViolationException _) {
            // Bought or given at the same moment: the table keeps one row per user and icon.
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "nick icon already owned";
            return;
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a nick icon over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give nick icon";
            return;
        }

        // Looked up again: a user who logged in during the write may have loaded the icon with their inventory.
        User online = userManager.getUser(info.getId());
        NickIconsComponent icons = online != null && online.getInventory() != null
                ? online.getInventory().getNickIconsComponent()
                : null;
        if (icons == null) {
            this.message = "offline";
            return;
        }
        if (icons.getNickIcon(nickIconId) == null) {
            icons.addNickIcon(new UserNickIcon(nickIconId, info.getId(), iconKey));
        }
        if (online.getClient() != null) {
            online.getClient().sendResponse(new UserNickIconsComposer(online));
        }
        this.message = "";
    }

    /** The key as the shop stores it: trimmed, lower case, without ".gif". */
    static String normalizeIconKey(String iconKey) {
        if (iconKey == null) {
            return "";
        }
        String normalized = iconKey.strip().toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".gif")) {
            normalized = normalized.substring(0, normalized.length() - 4);
        }
        return normalized;
    }

    /** Why the payload is refused, or null when the icon may be looked up. */
    static String check(GiveNickIconJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return ICON_KEY.matcher(normalizeIconKey(json.icon_key)).matches() ? null : "invalid nick icon";
    }

    static class GiveNickIconJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The icon's key in custom_nick_icons_catalog (icon_key), e.g. "star"; a trailing ".gif" is dropped. */
        @Size(max = 64, message = "invalid nick icon")
        public String icon_key = "";
    }
}
