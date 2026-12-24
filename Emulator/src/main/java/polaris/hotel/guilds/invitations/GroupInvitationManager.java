package polaris.hotel.guilds.invitations;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.GuildState;
import polaris.hotel.messenger.MessengerBuddy;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.guilds.GroupInvitationActionResultComposer;
import polaris.messages.outgoing.guilds.GroupInvitationChangedComposer;
import polaris.messages.outgoing.guilds.GroupInvitationCountComposer;
import polaris.messages.outgoing.guilds.GroupInvitationSentComposer;
import polaris.messages.outgoing.guilds.GroupInvitationSettingsComposer;
import polaris.messages.outgoing.guilds.GroupListResultComposer;

/**
 * Group invitations (AIR groups overview): who may invite whom, the invitations' life (invite, accept, reject,
 * cancel, reject all) and the packets that tell the players. An accepted invitation joins the group as a member the
 * way joining does (plugin join event, limits, group info, room rights, the WIRED membership trigger), whatever the
 * group's join setting. Invitations go when the group is deleted, when the user joins it another way and when they
 * are blocked from it.
 */
public final class GroupInvitationManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(GroupInvitationManager.class);

    /** The overview's rows per chunk; the client drops a reply with any other size. */
    public static final int CHUNK_SIZE = 100;
    /** The longest overview search text. */
    public static final int MAX_QUERY_LENGTH = 30;
    /** The members window's rows per page. */
    public static final int MEMBERS_PAGE_SIZE = 14;

    public static final int MODE_FRIENDS = 0;
    public static final int MODE_RELATIONSHIP = 1;
    public static final int MODE_NOBODY = 2;

    /** Trending groups count the members that joined in the last week. */
    static final int TRENDING_WINDOW_SECONDS = 7 * 24 * 60 * 60;

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd-MM-yyyy").withZone(ZoneId.systemDefault());

    /** What of the running hotel the invitations use. */
    public interface Hotel {
        User onlineUser(int userId);

        Guild guild(int guildId);

        GuildMember member(int guildId, int userId);

        /** Unix seconds. */
        int now();

        /** A monotonic clock for the throttle. */
        long nanos();

        /** Runs database work off the room thread. */
        void async(Runnable task);

        /** Whether plugins let the user join the group (the join event). */
        boolean mayJoin(Guild guild, User user);

        /** Publishes a join of an online user as joining does: group info, room rights, the WIRED trigger. */
        void joined(Guild guild, User user);
    }

    /** A page of the members window's invited list. */
    public record InvitedPage(List<GroupInvitationStore.InvitedMember> members, int total) {}

    private final GroupInvitationStore store;
    private final Hotel hotel;
    private final GroupInvitationThrottle throttle;

    public GroupInvitationManager(GroupInvitationStore store, Hotel hotel) {
        this.store = Objects.requireNonNull(store, "store");
        this.hotel = Objects.requireNonNull(hotel, "hotel");
        this.throttle = new GroupInvitationThrottle(hotel::nanos);
    }

    /** The invitations of the running hotel, on its database. */
    public static GroupInvitationManager live() {
        return new GroupInvitationManager(
                new JdbcGroupInvitationStore(() -> {
                    Database database = WiredPlatform.database();
                    return database != null ? database.getDataSource() : null;
                }),
                new LiveGroupInvitationHotel());
    }

    /** The running hotel's invitations, or null before the hotel is up. */
    public static GroupInvitationManager current() {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment != null ? environment.getGroupInvitationManager() : null;
    }

    // ---- inviting -------------------------------------------------------------------------------------------------

    /** C→S 2711: the inviter invites a friend to a group they own or administer; answered with 2326. */
    public int inviteFriend(User inviter, int guildId, int userId) {
        int code = this.inviteFriendResult(inviter, guildId, userId);
        send(inviter, new GroupInvitationSentComposer(guildId, userId, code));
        return code;
    }

    private int inviteFriendResult(User inviter, int guildId, int userId) {
        if (inviter == null || userId <= 0 || guildId <= 0) return GroupInvitationResults.INVALID_REQUEST;
        int inviterId = inviter.getUserInfo().getId();
        if (userId == inviterId) return GroupInvitationResults.INVALID_REQUEST;
        Guild guild = this.hotel.guild(guildId);
        if (guild == null) return GroupInvitationResults.GROUP_GONE;
        int permission = this.mayInvite(inviter, guild);
        if (permission != GroupInvitationResults.OK) return permission;
        MessengerBuddy friend =
                inviter.getMessenger() != null ? inviter.getMessenger().getFriend(userId) : null;
        if (friend == null) return GroupInvitationResults.FRIENDS_ONLY;
        return this.invitePlayer(inviter, guild, userId, 0, true);
    }

    /** C→S 1451: the inviter invites a user in their room to the room's group; answered with 2326. */
    public int inviteRoomUser(User inviter, int userId) {
        Room room = inviter != null && inviter.getUserInfo() != null
                ? inviter.getUserInfo().getCurrentRoom()
                : null;
        int guildId = room != null ? room.getGuildId() : 0;
        int code = this.inviteRoomUserResult(inviter, room, userId);
        send(inviter, new GroupInvitationSentComposer(guildId, userId, code));
        return code;
    }

    private int inviteRoomUserResult(User inviter, Room room, int userId) {
        if (inviter == null || userId <= 0) return GroupInvitationResults.INVALID_REQUEST;
        if (room == null || room.getGuildId() <= 0) return GroupInvitationResults.NOT_IN_THIS_ROOM;
        if (userId == inviter.getUserInfo().getId()) return GroupInvitationResults.INVALID_REQUEST;
        Guild guild = this.hotel.guild(room.getGuildId());
        if (guild == null || guild.getRoomId() != room.getId()) return GroupInvitationResults.NOT_IN_THIS_ROOM;
        int permission = this.mayInvite(inviter, guild);
        if (permission != GroupInvitationResults.OK) return permission;
        if (room.getUser(userId) == null) return GroupInvitationResults.INVITATION_GONE;
        // The settings exception: anyone may be invited to the group of the room they are visiting.
        return this.invitePlayer(inviter, guild, userId, room.getId(), false);
    }

    /**
     * Owners and admins may invite (staff with the group admin permission too); in a private (closed) group only
     * the owner, unless the group's settings let its admins invite there too.
     */
    int mayInvite(User inviter, Guild guild) {
        if (alwaysMayInvite(inviter, guild)) return GroupInvitationResults.OK;
        int inviterId = inviter.getUserInfo().getId();
        GuildMember member = this.hotel.member(guild.getId(), inviterId);
        if (member == null || member.getRank() != GuildRank.ADMIN) return GroupInvitationResults.NO_PERMISSION;
        return ownerOnly(guild) ? GroupInvitationResults.OWNER_ONLY : GroupInvitationResults.OK;
    }

    private static boolean alwaysMayInvite(User inviter, Guild guild) {
        return guild.getOwnerId() == inviter.getUserInfo().getId() || inviter.hasPermission(Permission.ACC_GUILD_ADMIN);
    }

    /** Whether this user hears that inviting is the owner's alone; never the owner or staff, who may invite. */
    public static boolean ownerOnlyFor(User user, Guild guild) {
        return ownerOnly(guild) && !alwaysMayInvite(user, guild);
    }

    /** A private group whose settings leave inviting to the owner. */
    static boolean ownerOnly(Guild guild) {
        return (guild.getState() == GuildState.CLOSED || guild.getState() == GuildState.LARGE_CLOSED)
                && !guild.allowsPrivateInvitations();
    }

    private int invitePlayer(User inviter, Guild guild, int userId, int roomId, boolean checkSetting) {
        int inviterId = inviter.getUserInfo().getId();
        try {
            if (inviter.getUserStats().userBlocked(userId) || this.store.blockedEitherWay(inviterId, userId)) {
                return GroupInvitationResults.BLOCKED;
            }
            if (guild.getOwnerId() == userId) return GroupInvitationResults.ALREADY_MEMBER;
            if (checkSetting && !this.settingAllows(userId, inviterId)) return GroupInvitationResults.SETTINGS_REFUSE;
            if (!this.throttle.allows(inviterId, userId, guild.getId())) return GroupInvitationResults.TOO_MANY;
            return this.create(guild, userId, inviterId, inviter.getUserInfo().getUsername(), roomId);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not invite user {} to group {}", userId, guild.getId(), e);
            return GroupInvitationResults.TRY_AGAIN;
        }
    }

    /**
     * The invitee's setting, for an invitation from the invite friends window (the inviter is a friend): 0 any
     * friend, 1 only a friend the invitee gave a relationship status (heart, smile or skull) in their friend list, 2
     * nobody.
     */
    boolean settingAllows(int userId, int inviterId) throws SQLException {
        return switch (this.store.inviteMode(userId)) {
            case MODE_NOBODY -> false;
            case MODE_RELATIONSHIP -> this.store.relation(userId, inviterId) > 0;
            default -> true;
        };
    }

    private int create(Guild guild, int userId, int inviterId, String inviterName, int roomId) throws SQLException {
        GroupInvitationStore.Created created =
                this.store.create(guild.getId(), userId, inviterId, roomId, this.hotel.now());
        if (created.code() != GroupInvitationResults.OK) return created.code();
        this.throttle.record(inviterId, userId, guild.getId());
        GroupInvitation invitation = created.invitation();
        GroupInvitation named = new GroupInvitation(
                invitation.id(),
                invitation.guildId(),
                invitation.userId(),
                inviterId,
                invitation.roomId(),
                invitation.createdAt(),
                inviterId == 0 ? "" : inviterName);
        User invitee = this.hotel.onlineUser(userId);
        if (invitee != null) {
            send(
                    invitee,
                    GroupInvitationChangedComposer.added(
                            named, GroupSummary.of(guild, GroupSummary.ROLE_NONE), this.store.count(userId)));
        }
        return GroupInvitationResults.OK;
    }

    /**
     * wf_act_invite_group: invites the users to the group "by WIRED" (inviter 0) from the room, ignoring their
     * settings and silently skipping the owner, members and users already invited. A user the room's WIRED tried to
     * invite too often lately ({@link GroupInvitationThrottle#allowsWired}) is skipped and {@code onLimit} runs. The
     * database work runs off the room thread.
     */
    public void inviteByWired(Guild guild, Collection<User> users, int roomId, Runnable onLimit) {
        if (guild == null || users == null || users.isEmpty()) return;
        List<Integer> targets = new ArrayList<>();
        for (User user : users) {
            if (user == null || user.getUserInfo() == null) continue;
            int userId = user.getUserInfo().getId();
            if (userId == guild.getOwnerId() || user.getUserStats().hasGuild(guild.getId())) continue;
            if (!targets.contains(userId)) targets.add(userId);
        }
        if (targets.isEmpty()) return;
        this.hotel.async(() -> {
            for (int userId : targets) {
                try {
                    if (this.store.forUser(userId).stream().anyMatch(pending -> pending.guildId() == guild.getId())) {
                        continue;
                    }
                    if (!this.throttle.allowsWired(roomId, userId)) {
                        if (onLimit != null) onLimit.run();
                        continue;
                    }
                    this.create(guild, userId, 0, "", roomId);
                } catch (SQLException | RuntimeException e) {
                    LOGGER.error("WIRED could not invite user {} to group {}", userId, guild.getId(), e);
                }
            }
        });
    }

    // ---- answering ------------------------------------------------------------------------------------------------

    /** C→S 187: the user accepts (0) or rejects (1) an invitation; answered with 2354. */
    public void respond(User user, int invitationId, int answer) {
        if (user == null) return;
        if (answer == 0) this.accept(user, invitationId);
        else if (answer == 1) this.reject(user, invitationId);
        else
            send(
                    user,
                    new GroupInvitationActionResultComposer(
                            invitationId,
                            0,
                            GroupInvitationActionResultComposer.REJECT,
                            GroupInvitationResults.INVALID_REQUEST,
                            true,
                            -1,
                            null));
    }

    private void reject(User user, int invitationId) {
        int userId = user.getUserInfo().getId();
        int code = GroupInvitationResults.OK;
        int guildId = 0;
        try {
            GroupInvitation invitation = this.store.find(invitationId);
            if (invitation == null || invitation.userId() != userId || this.store.delete(invitationId) == null) {
                code = GroupInvitationResults.INVITATION_GONE;
            } else {
                guildId = invitation.guildId();
            }
            send(
                    user,
                    new GroupInvitationActionResultComposer(
                            invitationId,
                            guildId,
                            GroupInvitationActionResultComposer.REJECT,
                            code,
                            false,
                            this.store.count(userId),
                            null));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not reject group invitation {}", invitationId, e);
            send(
                    user,
                    new GroupInvitationActionResultComposer(
                            invitationId,
                            guildId,
                            GroupInvitationActionResultComposer.REJECT,
                            GroupInvitationResults.TRY_AGAIN,
                            true,
                            -1,
                            null));
        }
    }

    private void accept(User user, int invitationId) {
        int userId = user.getUserInfo().getId();
        int guildId = 0;
        try {
            GroupInvitation invitation = this.store.find(invitationId);
            if (invitation == null || invitation.userId() != userId) {
                this.acceptResult(user, invitationId, 0, GroupInvitationResults.INVITATION_GONE, false, null);
                return;
            }
            guildId = invitation.guildId();
            Guild guild = this.hotel.guild(guildId);
            if (guild == null) {
                this.store.delete(invitationId);
                this.acceptResult(user, invitationId, guildId, GroupInvitationResults.GROUP_GONE, false, null);
                return;
            }
            if (!this.hotel.mayJoin(guild, user)) {
                this.acceptResult(
                        user, invitationId, guildId, GroupInvitationResults.TRY_AGAIN, true, summary(guild, 0));
                return;
            }

            GroupInvitationStore.Accepted accepted = this.store.accept(invitationId, userId, this.hotel.now());
            int code = accepted.code();
            if (code != GroupInvitationResults.OK) {
                boolean kept =
                        code == GroupInvitationResults.GROUP_FULL || code == GroupInvitationResults.MEMBERSHIP_LIMIT;
                this.acceptResult(user, invitationId, guildId, code, kept, kept ? summary(guild, 0) : null);
                return;
            }

            if (accepted.wasRequest()) guild.decreaseRequestCount();
            guild.increaseMemberCount();
            user.getUserStats().addGuild(guildId);
            this.hotel.joined(guild, user);
            this.acceptResult(
                    user,
                    invitationId,
                    guildId,
                    GroupInvitationResults.OK,
                    false,
                    GroupSummary.of(guild, GroupSummary.ROLE_MEMBER));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not accept group invitation {}", invitationId, e);
            this.acceptResult(user, invitationId, guildId, GroupInvitationResults.TRY_AGAIN, true, null);
        }
    }

    private void acceptResult(
            User user, int invitationId, int guildId, int code, boolean stillExists, GroupSummary group) {
        send(
                user,
                new GroupInvitationActionResultComposer(
                        invitationId,
                        guildId,
                        GroupInvitationActionResultComposer.ACCEPT,
                        code,
                        stillExists,
                        this.countOrUnknown(user.getUserInfo().getId()),
                        group));
    }

    private static GroupSummary summary(Guild guild, int role) {
        return GroupSummary.of(guild, role);
    }

    /** C→S 757: the user rejects every pending invitation; answered with 2354 action 3. */
    public void rejectAll(User user) {
        if (user == null) return;
        int code = GroupInvitationResults.OK;
        try {
            this.store.deleteAllFor(user.getUserInfo().getId());
        } catch (SQLException | RuntimeException e) {
            LOGGER.error(
                    "Could not reject the group invitations of user {}",
                    user.getUserInfo().getId(),
                    e);
            code = GroupInvitationResults.TRY_AGAIN;
        }
        send(
                user,
                new GroupInvitationActionResultComposer(
                        0,
                        0,
                        GroupInvitationActionResultComposer.REJECT_ALL,
                        code,
                        false,
                        this.countOrUnknown(user.getUserInfo().getId()),
                        null));
    }

    /** C→S 2411: an owner or admin of the group cancels an invitation; 2354 action 2 to them, 1022 to the invitee. */
    public void cancel(User manager, int guildId, int invitationId) {
        if (manager == null) return;
        int code;
        try {
            Guild guild = this.hotel.guild(guildId);
            GroupInvitation invitation = this.store.find(invitationId);
            if (guild == null) {
                code = GroupInvitationResults.GROUP_GONE;
            } else if (this.mayManage(manager, guild) != GroupInvitationResults.OK) {
                code = GroupInvitationResults.NO_PERMISSION;
            } else if (invitation == null || invitation.guildId() != guildId) {
                code = GroupInvitationResults.INVITATION_GONE;
            } else if (this.store.delete(invitationId) == null) {
                code = GroupInvitationResults.INVITATION_GONE;
            } else {
                code = GroupInvitationResults.OK;
                this.notifyRemoved(invitation);
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not cancel group invitation {}", invitationId, e);
            send(
                    manager,
                    new GroupInvitationActionResultComposer(
                            invitationId,
                            guildId,
                            GroupInvitationActionResultComposer.CANCEL,
                            GroupInvitationResults.TRY_AGAIN,
                            true,
                            -1,
                            null));
            return;
        }
        send(
                manager,
                new GroupInvitationActionResultComposer(
                        invitationId,
                        guildId,
                        GroupInvitationActionResultComposer.CANCEL,
                        code,
                        code == GroupInvitationResults.NO_PERMISSION,
                        -1,
                        null));
    }

    /** Owners, admins and staff with the group admin permission manage a group's invitations. */
    int mayManage(User user, Guild guild) {
        int userId = user.getUserInfo().getId();
        if (guild.getOwnerId() == userId || user.hasPermission(Permission.ACC_GUILD_ADMIN)) {
            return GroupInvitationResults.OK;
        }
        GuildMember member = this.hotel.member(guild.getId(), userId);
        return member != null && (member.getRank() == GuildRank.ADMIN || member.getRank() == GuildRank.OWNER)
                ? GroupInvitationResults.OK
                : GroupInvitationResults.NO_PERMISSION;
    }

    // ---- clean-up -------------------------------------------------------------------------------------------------

    /**
     * Cancels the user's invitation to the group, if any, and tells them (the remove-from-group box's "cancel the
     * invitation", a join another way, a block). Returns whether one went.
     */
    public boolean cancelFor(int guildId, int userId) {
        if (guildId <= 0 || userId <= 0) return false;
        try {
            GroupInvitation invitation = this.store.deleteFor(guildId, userId);
            if (invitation == null) return false;
            this.notifyRemoved(invitation);
            return true;
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not cancel the invitation of user {} to group {}", userId, guildId, e);
            return false;
        }
    }

    /** The group's pending invitations, read before the group is deleted so the invitees can be told after. */
    public List<GroupInvitation> pendingOfGuild(int guildId) {
        try {
            return this.store.forGuild(guildId);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not read the invitations of group {}", guildId, e);
            return List.of();
        }
    }

    /** Tells the online invitees that these invitations went (their rows are already deleted). */
    public void removed(Collection<GroupInvitation> invitations) {
        for (GroupInvitation invitation : invitations) this.notifyRemoved(invitation);
    }

    private void notifyRemoved(GroupInvitation invitation) {
        User invitee = this.hotel.onlineUser(invitation.userId());
        if (invitee == null) return;
        send(invitee, GroupInvitationChangedComposer.removed(invitation, this.countOrUnknown(invitation.userId())));
    }

    // ---- reading --------------------------------------------------------------------------------------------------

    /** S→C 1937 after login: the client never asks for the count. */
    public void sendCount(User user) {
        if (user == null || user.getUserInfo() == null) return;
        int count = this.countOrUnknown(user.getUserInfo().getId());
        send(user, new GroupInvitationCountComposer(Math.max(0, count)));
    }

    private int countOrUnknown(int userId) {
        try {
            return this.store.count(userId);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not count the group invitations of user {}", userId, e);
            return -1;
        }
    }

    /** C→S 9500: answered with 3946. */
    public void sendSettings(User user) {
        if (user == null) return;
        try {
            send(
                    user,
                    new GroupInvitationSettingsComposer(
                            GroupInvitationResults.OK,
                            clampMode(this.store.inviteMode(user.getUserInfo().getId()))));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error(
                    "Could not read the group invitation setting of user {}",
                    user.getUserInfo().getId(),
                    e);
            send(user, new GroupInvitationSettingsComposer(GroupInvitationResults.TRY_AGAIN, MODE_FRIENDS));
        }
    }

    /** C→S 9499: saves 0..2 and answers 3946 with the saved mode (the old one and a result code on a failure). */
    public void saveSettings(User user, int mode) {
        if (user == null) return;
        int userId = user.getUserInfo().getId();
        if (mode < MODE_FRIENDS || mode > MODE_NOBODY) {
            this.sendSettingsResult(user, GroupInvitationResults.INVALID_REQUEST);
            return;
        }
        try {
            this.store.saveInviteMode(userId, mode);
            send(user, new GroupInvitationSettingsComposer(GroupInvitationResults.OK, mode));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not save the group invitation setting of user {}", userId, e);
            this.sendSettingsResult(user, GroupInvitationResults.TRY_AGAIN);
        }
    }

    private void sendSettingsResult(User user, int code) {
        int saved = MODE_FRIENDS;
        try {
            saved = clampMode(this.store.inviteMode(user.getUserInfo().getId()));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error(
                    "Could not read the group invitation setting of user {}",
                    user.getUserInfo().getId(),
                    e);
        }
        send(user, new GroupInvitationSettingsComposer(code, saved));
    }

    private static int clampMode(int mode) {
        return mode < MODE_FRIENDS || mode > MODE_NOBODY ? MODE_FRIENDS : mode;
    }

    /** The overview's list without a chosen order. */
    public void sendGroupList(User user, int requestId, int listType, int chunkIndex, String query) {
        this.sendGroupList(user, requestId, listType, chunkIndex, query, GroupListOrder.UNSORTED);
    }

    /**
     * C→S 2562: a chunk of one of the overview's lists, answered with 9501. The order ({@link GroupListOrder}) is for
     * the user's own lists; the invitations, trending and newest lists have theirs.
     */
    public void sendGroupList(User user, int requestId, int listType, int chunkIndex, String query, int sortOrder) {
        if (user == null) return;
        String normalized = normalizeQuery(query);
        int code = GroupInvitationResults.OK;
        int total = 0;
        List<GroupListEntry> entries = List.of();
        if (listType < GroupListEntry.LIST_ALL || listType > GroupListEntry.LIST_NEWEST || chunkIndex < 0) {
            code = GroupInvitationResults.INVALID_REQUEST;
        } else {
            try {
                List<GroupListEntry> all = new ArrayList<>();
                total = this.listChunk(user, listType, chunkIndex, normalized, sortOrder, all);
                entries = all;
            } catch (SQLException | RuntimeException e) {
                LOGGER.error(
                        "Could not list groups {} for user {}",
                        listType,
                        user.getUserInfo().getId(),
                        e);
                code = GroupInvitationResults.TRY_AGAIN;
                total = 0;
            }
        }
        send(
                user,
                new GroupListResultComposer(
                        requestId, code, listType, Math.max(0, chunkIndex), CHUNK_SIZE, normalized, total, entries));
    }

    static String normalizeQuery(String query) {
        String trimmed = query == null ? "" : query.trim();
        return trimmed.length() > MAX_QUERY_LENGTH ? trimmed.substring(0, MAX_QUERY_LENGTH) : trimmed;
    }

    private int listChunk(
            User user, int listType, int chunkIndex, String query, int sortOrder, List<GroupListEntry> out)
            throws SQLException {
        int userId = user.getUserInfo().getId();
        int offset = chunkIndex * CHUNK_SIZE;
        if (listType == GroupListEntry.LIST_TRENDING || listType == GroupListEntry.LIST_NEWEST) {
            boolean trending = listType == GroupListEntry.LIST_TRENDING;
            int since = this.hotel.now() - TRENDING_WINDOW_SECONDS;
            List<GroupInvitationStore.Ranked> ranked = trending
                    ? this.store.trending(query, since, offset, CHUNK_SIZE)
                    : this.store.newest(query, offset, CHUNK_SIZE);
            List<GroupInvitationStore.Membership> memberships = this.store.memberships(userId);
            for (GroupInvitationStore.Ranked row : ranked) {
                Guild guild = this.hotel.guild(row.guildId());
                if (guild == null) continue;
                GroupSummary summary = GroupSummary.of(guild, role(guild, userId, memberships));
                out.add(new GroupListEntry(
                        summary,
                        0,
                        0,
                        "",
                        trending ? row.score() : 0,
                        trending ? "" : DATE.format(Instant.ofEpochSecond(row.score()))));
            }
            return trending ? this.store.countTrending(query, since) : this.store.countNewest(query);
        }

        List<GroupListEntry> rows = new ArrayList<>();
        if (listType == GroupListEntry.LIST_INVITATIONS) {
            for (GroupInvitation invitation : this.store.forUser(userId)) {
                Guild guild = this.hotel.guild(invitation.guildId());
                if (guild == null || !matches(guild, query)) continue;
                rows.add(new GroupListEntry(
                        GroupSummary.of(guild, GroupSummary.ROLE_NONE),
                        invitation.id(),
                        invitation.inviterId(),
                        invitation.inviterName(),
                        0,
                        ""));
            }
        } else {
            List<GroupInvitationStore.Membership> memberships = this.store.memberships(userId);
            List<GroupListOrder.Row> own = new ArrayList<>();
            for (GroupInvitationStore.Membership membership : memberships) {
                Guild guild = this.hotel.guild(membership.guildId());
                if (guild == null || !matches(guild, query)) continue;
                int role = role(guild, userId, memberships);
                if (listType == GroupListEntry.LIST_OWNED && role != GroupSummary.ROLE_OWNER) continue;
                if (listType == GroupListEntry.LIST_ADMINISTRATED && role != GroupSummary.ROLE_ADMIN) continue;
                own.add(new GroupListOrder.Row(GroupListEntry.of(GroupSummary.of(guild, role)), membership.since()));
            }
            GroupListOrder.sort(own, sortOrder);
            for (GroupListOrder.Row row : own) rows.add(row.entry());
        }
        int from = Math.min(offset, rows.size());
        out.addAll(rows.subList(from, Math.min(rows.size(), from + CHUNK_SIZE)));
        return rows.size();
    }

    private static boolean matches(Guild guild, String query) {
        return query.isEmpty()
                || (guild.getName() != null
                        && guild.getName().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)));
    }

    static int role(Guild guild, int userId, List<GroupInvitationStore.Membership> memberships) {
        if (guild.getOwnerId() == userId) return GroupSummary.ROLE_OWNER;
        for (GroupInvitationStore.Membership membership : memberships) {
            if (membership.guildId() != guild.getId()) continue;
            if (membership.level() == GuildRank.OWNER.type) return GroupSummary.ROLE_OWNER;
            return membership.level() == GuildRank.ADMIN.type ? GroupSummary.ROLE_ADMIN : GroupSummary.ROLE_MEMBER;
        }
        return GroupSummary.ROLE_NONE;
    }

    /** The members window's "invited" list (search type 4): a page of 14, newest first. */
    public InvitedPage invitedPage(Guild guild, int page, String query) {
        try {
            String filter = query == null ? "" : query;
            return new InvitedPage(
                    this.store.invitedMembers(guild.getId(), filter, page * MEMBERS_PAGE_SIZE, MEMBERS_PAGE_SIZE),
                    this.store.countInvitedMembers(guild.getId(), filter));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not list the invitations of group {}", guild.getId(), e);
            return new InvitedPage(List.of(), 0);
        }
    }

    private static void send(User user, MessageComposer composer) {
        if (user != null && user.getClient() != null) user.getClient().sendResponse(composer);
    }
}
