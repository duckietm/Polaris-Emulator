package polaris.hotel.modtool;

import polaris.WiredPlatform;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.outgoing.modtool.ModToolIssueHandledComposer;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

/**
 * The separate {@code acc_modtool_*} permissions behind the moderation tool. The client greys out what a rank may not
 * do; with {@link #SETTING} on, the server refuses it as well. Off, {@code acc_supporttool} alone opens every action,
 * as it always did.
 */
public final class ModToolPermissions {
    public static final String SETTING = "modtools.permissions.per_action";
    static final String REFUSED = "You have insufficient permissions.";

    private ModToolPermissions() {}

    /** Whether each action needs its own permission next to {@code acc_supporttool}. */
    public static boolean perAction() {
        var configuration = WiredPlatform.configuration();

        return configuration != null && configuration.getBoolean(SETTING, false);
    }

    public static boolean allows(User staff, String permission) {
        return !perAction() || staff.hasPermission(permission);
    }

    /** A default sanction is a ban or something lighter; a mute or trade lock goes with the warnings. */
    public static String permissionFor(String sanctionType) {
        return ModToolDefaultSanction.BAN.equals(sanctionType)
                ? Permission.ACC_MODTOOL_USER_BAN
                : Permission.ACC_MODTOOL_USER_ALERT;
    }

    /** True when the action on {@code userId} may not go ahead; the moderator is told that nothing was done. */
    public static boolean refusesAction(GameClient client, String permission, int userId) {
        if (allows(client.getUser(), permission)) return false;

        client.sendResponse(new ModeratorActionResultComposer(userId, false));

        return true;
    }

    /** True when the moderator may not see or do this; there is no single user to report back about. */
    public static boolean refuses(GameClient client, String permission) {
        if (allows(client.getUser(), permission)) return false;

        client.sendResponse(new ModToolIssueHandledComposer(REFUSED));

        return true;
    }
}
