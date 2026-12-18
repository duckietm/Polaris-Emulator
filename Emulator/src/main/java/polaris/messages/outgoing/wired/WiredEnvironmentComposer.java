package polaris.messages.outgoing.wired;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.WiredPlatform;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.effects.WiredEffectGiveAchievement;
import polaris.hotel.items.interactions.wired.extra.WiredExtraAchievementEnabler;
import polaris.hotel.items.interactions.wired.triggers.WiredTriggerUserClicksUser;
import polaris.hotel.rooms.Room;
import polaris.hotel.wired.core.WiredHotelProgressPolicy;
import polaris.hotel.wiredofficial.WiredContextMenus;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Official AIR 13 {@code WiredEnvironment} (347), sent on room entry.
 *
 * <p>{@code hasClickUserWired} tells the client to route avatar clicks through the server instead
 * of opening the menu itself; {@code enabledAchievements} lists the achievements the room's wired
 * can hand out, which is what gates the room-tools achievements button: those of the give-achievement
 * boxes, and those the room's achievement enablers name that the hotel lets wired progress.
 *
 * <p>Then the Wired UI flags: {@code listenedUIInputs}, every input identifier a wf_trg_ui_input in the room
 * listens for (the client waits for the server to close a window after such an input), and
 * {@code hasCustomInputUI}, whether the room has a Wired UI furni (the client warns players once).
 *
 * <p>Last {@code hasFurniContextMenu}: whether the room has wired context menu items for furni, so the client reports
 * furni clicks. {@code hasClickUserWired} is also set by context menu items for units.
 */
public class WiredEnvironmentComposer extends MessageComposer {
    private final Room room;

    public WiredEnvironmentComposer(Room room) {
        this.room = room;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredEnvironmentComposer);

        this.response.appendBoolean(hasClickUserWired(this.room));

        List<String> achievements = enabledAchievements(this.room);
        this.response.appendInt(achievements.size());

        for (String achievement : achievements) {
            this.response.appendString(achievement);
        }

        List<String> listenedInputs = WiredUISupport.listenedInputs(this.room);
        this.response.appendInt(listenedInputs.size());
        for (String input : listenedInputs) {
            this.response.appendString(input);
        }
        this.response.appendBoolean(WiredUISupport.hasCustomInputUI(this.room));
        this.response.appendBoolean(WiredContextMenus.hasMenu(this.room, false));

        return this.response;
    }

    private static boolean hasClickUserWired(Room room) {
        if (room == null || room.getRoomSpecialTypes() == null) {
            return false;
        }

        for (InteractionWiredTrigger trigger : room.getRoomSpecialTypes().getTriggers()) {
            if (trigger instanceof WiredTriggerUserClicksUser) {
                return true;
            }
        }

        // Unit clicks also open the room's wired context menus.
        return WiredContextMenus.hasMenu(room, true);
    }

    private static List<String> enabledAchievements(Room room) {
        Set<String> achievements = new LinkedHashSet<>();

        if (room != null && room.getRoomSpecialTypes() != null) {
            for (InteractionWiredEffect effect : room.getRoomSpecialTypes().getEffects()) {
                if (!(effect instanceof WiredEffectGiveAchievement)) {
                    continue;
                }

                String achievement = ((WiredEffectGiveAchievement) effect).getAchievement();

                if (achievement != null && !achievement.isBlank()) {
                    achievements.add(achievement);
                }
            }

            WiredHotelProgressPolicy policy = WiredHotelProgressPolicy.achievements(WiredPlatform.configuration());
            if (policy.enabled()) {
                for (String achievement : WiredExtraAchievementEnabler.declaredAchievements(room)) {
                    if (policy.allows(achievement)) {
                        achievements.add(achievement);
                    }
                }
            }
        }

        return new ArrayList<>(achievements);
    }
}
