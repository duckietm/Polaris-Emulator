package polaris.hotel.modtool;

import java.util.List;
import polaris.WiredPlatform;
import polaris.hotel.users.User;

/**
 * What "Default sanction" stands for, for one user and topic. The preview the moderator sees and the sanction that is
 * applied are both read from here, so they are always the same: the user's next step of the sanction ladder while
 * {@code hotel.sanctions.enabled} is on, otherwise the preset of the topic, otherwise a warning.
 *
 * @param type          ALERT, MUTE or BAN
 * @param name          what the preview calls it: the type of the ladder step or the name of the preset
 * @param hours         how long it lasts, 0 for a warning
 * @param probationDays the probation of the ladder step, 0 without a ladder
 * @param lastLevel     the ladder level the user is on, -1 when the ladder is not used
 * @param message       the text of the preset, empty without one
 */
public record ModToolDefaultSanction(
        String type, String name, int hours, int probationDays, int lastLevel, String message) {
    static final String ALERT = "ALERT";
    static final String MUTE = "MUTE";
    static final String BAN = "BAN";
    private static final int NO_LADDER = -1;

    /** The default sanction for {@code targetId} when the report is about {@code topic} (null: no topic chosen). */
    public static ModToolDefaultSanction of(CfhTopic topic, int targetId) {
        ModToolPreset preset = topic == null ? null : topic.defaultSanction;
        String message = preset == null || preset.message == null ? "" : preset.message;
        var configuration = WiredPlatform.configuration();
        var environment = WiredPlatform.gameEnvironment();

        if (targetId > 0
                && configuration != null
                && environment != null
                && configuration.getBoolean("hotel.sanctions.enabled")) {
            ModToolSanctions sanctions = environment.getModToolSanctions();
            List<ModToolSanctionItem> earlier = sanctions.getSanctions(targetId).get(targetId);
            int lastLevel = earlier == null || earlier.isEmpty() ? 0 : earlier.getLast().sanctionLevel;
            ModToolSanctionLevelItem step = sanctions.levelAfter(lastLevel);

            if (step != null) {
                return new ModToolDefaultSanction(
                        step.sanctionType,
                        step.sanctionType,
                        ModToolSanctions.appliedHours(step, ModToolSanctions.muteHours(step)),
                        step.sanctionProbationDays,
                        lastLevel,
                        message);
            }
        }

        return ofPreset(preset, message);
    }

    /** The preset's lengths are hours: its "1 hour ban" holds 1 and its "7 days ban" 168. */
    static ModToolDefaultSanction ofPreset(ModToolPreset preset, String message) {
        if (preset != null && preset.banLength > 0) {
            return new ModToolDefaultSanction(BAN, preset.name, preset.banLength, 0, NO_LADDER, message);
        }

        if (preset != null && preset.muteLength > 0) {
            return new ModToolDefaultSanction(MUTE, preset.name, preset.muteLength, 0, NO_LADDER, message);
        }

        return new ModToolDefaultSanction(ALERT, preset == null ? ALERT : preset.name, 0, 0, NO_LADDER, message);
    }

    public boolean isMute() {
        return MUTE.equals(this.type);
    }

    /**
     * Applies it, with its counter and record.
     *
     * @param reason what the moderator typed, or empty for the preset's own text
     * @return false when nothing was applied: a warning needs the user online, and some users cannot be muted
     */
    public boolean apply(User moderator, int userId, int topicId, String reason) {
        String text = reason == null || reason.isEmpty() ? this.message : reason;

        if (text.isEmpty()) text = ModToolPickedSanction.defaultReason();

        if (this.lastLevel == NO_LADDER) {
            return switch (this.type) {
                case BAN ->
                    ModToolPickedSanction.ban(
                            moderator, userId, text, ModToolManager.hoursToSeconds(this.hours), topicId);
                case MUTE -> ModToolPickedSanction.mute(moderator, userId, text, this.hours);
                default -> ModToolPickedSanction.alert(moderator, userId, text);
            };
        }

        if (!ModToolManager.canModerateTarget(moderator, userId)) return false;

        int mutedUntil = this.isMute()
                ? ModToolManager.banExpiry(WiredPlatform.unixTimestamp(), ModToolManager.hoursToSeconds(this.hours))
                : 0;

        WiredPlatform.gameEnvironment()
                .getModToolSanctions()
                .run(userId, moderator, this.lastLevel, topicId, text, 0, this.isMute(), mutedUntil);

        if (BAN.equals(this.type)) {
            ModToolManager.bumpUserSettingCounter(userId, "cfh_bans");
        } else {
            ModToolPickedSanction.countCaution(moderator, userId, this.type, text, this.hours);
        }

        return true;
    }
}
