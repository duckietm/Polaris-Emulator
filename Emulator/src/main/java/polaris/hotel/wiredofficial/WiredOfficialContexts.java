package polaris.hotel.wiredofficial;

import java.util.List;
import java.util.function.Consumer;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.items.interactions.wiredofficial.WiredConditionUserHasUserEffect;
import polaris.hotel.items.interactions.wiredofficial.WiredEffectGiveUserEffect;
import polaris.hotel.items.interactions.wiredofficial.WiredEffectInviteToGroup;
import polaris.hotel.items.interactions.wiredofficial.WiredEffectRemoveFromGroup;
import polaris.hotel.items.interactions.wiredofficial.WiredEffectSetSpeechVisibility;
import polaris.hotel.items.interactions.wiredofficial.WiredExtraContextMenuItem;
import polaris.hotel.items.interactions.wiredofficial.WiredTriggerClickContextMenu;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;

/**
 * The wired context entries of the official boxes' editors, each only for the boxes that use it: 9 the groups the
 * room's owner owns ({@code int n, (int groupId, string name) * n}), 12 whether the stack has a "user says keyword"
 * trigger ({@code bool}), 13 the effect list ({@code int n, int effectId * n}) and 11 the room's context menu buttons
 * for the click context menu trigger ({@code int n, (int id, string buttonId, bool userMenu) * n}).
 */
public final class WiredOfficialContexts {
    public static final int OWNED_GROUPS = 9;
    public static final int SPEECH_VISIBILITY = 12;
    public static final int USER_EFFECT_IDS = 13;
    public static final int CONTEXT_MENU_OPTIONS = 11;

    private WiredOfficialContexts() {}

    /** Writes the box's whole context block (count and entries), or null for a box without one. */
    public static Consumer<ServerMessage> writerFor(Object box) {
        if (!(box instanceof UserItem item)) return null;
        if (box instanceof WiredEffectGiveUserEffect || box instanceof WiredConditionUserHasUserEffect) {
            return out -> writeEffects(out, WiredUserEffects.allowedEffects(roomOf(item)));
        }
        if (box instanceof WiredEffectInviteToGroup || box instanceof WiredEffectRemoveFromGroup) {
            return out -> writeGroups(out, WiredGroupMembership.ownedGroups(item.getUserId()));
        }
        if (box instanceof WiredTriggerClickContextMenu) {
            return out -> writeContextMenuOptions(out, WiredContextMenus.buttons(roomOf(item)));
        }
        if (box instanceof WiredEffectSetSpeechVisibility) {
            return out -> {
                out.appendInt(1);
                out.appendInt(SPEECH_VISIBILITY);
                out.appendBoolean(WiredSpeechVisibility.hasKeywordTrigger(roomOf(item), item));
            };
        }
        return null;
    }

    static void writeEffects(ServerMessage out, List<Integer> effects) {
        out.appendInt(1);
        out.appendInt(USER_EFFECT_IDS);
        out.appendInt(effects.size());
        for (int effect : effects) out.appendInt(effect);
    }

    /** Context entry 11 (AIR ContextMenuOptions): {@code int n, n x (int id, string buttonId, bool userMenu)}. */
    static void writeContextMenuOptions(ServerMessage out, List<WiredExtraContextMenuItem> buttons) {
        out.appendInt(1);
        out.appendInt(CONTEXT_MENU_OPTIONS);
        out.appendInt(buttons.size());
        for (WiredExtraContextMenuItem button : buttons) {
            out.appendInt(BuildersClubItemIds.toWire(button.getId()));
            out.appendString(button.data().buttonId());
            out.appendBoolean(button.data().isUserMenu());
        }
    }

    static void writeGroups(ServerMessage out, List<Guild> groups) {
        out.appendInt(1);
        out.appendInt(OWNED_GROUPS);
        out.appendInt(groups.size());
        for (Guild guild : groups) {
            out.appendInt(guild.getId());
            out.appendString(guild.getName());
        }
    }

    private static Room roomOf(UserItem item) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        if (environment == null || environment.getRoomManager() == null || item.getRoomId() <= 0) return null;
        return environment.getRoomManager().getRoom(item.getRoomId());
    }
}
