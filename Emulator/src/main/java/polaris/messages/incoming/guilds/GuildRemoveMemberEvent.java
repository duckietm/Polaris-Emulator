package polaris.messages.incoming.guilds;

import polaris.Emulator;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.guilds.GuildFavoriteRoomUserUpdateComposer;
import polaris.messages.outgoing.guilds.GuildInfoComposer;
import polaris.messages.outgoing.guilds.GuildRefreshMembersListComposer;
import polaris.plugin.events.guilds.GuildRemovedMemberEvent;

public class GuildRemoveMemberEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int guildId = this.packet.readInt();
        int userId = this.packet.readInt();
        boolean block = this.packet.readBoolean(); // AIR 13 KickMember third field; false when a client omits it

        if (!GuildInputGuard.arePositiveIds(guildId, userId)) {
            return;
        }

        Guild guild = Emulator.getGameEnvironment().getGuildManager().getGuild(guildId);

        if (guild == null) {
            return;
        }

        GuildMember member =
                Emulator.getGameEnvironment().getGuildManager().getGuildMember(guild, this.client.getUser());

        if (member == null) {
            return;
        }

        if (userId == guild.getOwnerId()) {
            return;
        }

        GuildMember targetMember =
                Emulator.getGameEnvironment().getGuildManager().getGuildMember(guildId, userId);
        if (targetMember == null) {
            return;
        }

        boolean actorIsGuildOwner =
                guild.getOwnerId() == this.client.getUser().getUserInfo().getId()
                        || member.getRank().equals(GuildRank.OWNER);
        boolean actorIsGlobalGuildAdmin = this.client.getUser().hasPermission(Permission.ACC_GUILD_ADMIN);
        // Leaving is the same packet with the user's own id: an admin may always leave, only others' admin rows are
        // for the owner.
        if (userId != this.client.getUser().getUserInfo().getId()
                && (targetMember.getRank().equals(GuildRank.ADMIN)
                        || targetMember.getRank().equals(GuildRank.OWNER))
                && !actorIsGuildOwner
                && !actorIsGlobalGuildAdmin) {
            return;
        }

        if (userId == this.client.getUser().getUserInfo().getId()
                || guild.getOwnerId() == this.client.getUser().getUserInfo().getId()
                || member.getRank().equals(GuildRank.OWNER)
                || member.getRank().equals(GuildRank.ADMIN)
                || this.client.getUser().hasPermission(Permission.ACC_GUILD_ADMIN)) {
            User user = Emulator.getGameEnvironment().getUserManager().getUser(userId);
            GuildRemovedMemberEvent removedMemberEvent = new GuildRemovedMemberEvent(guild, userId, user);
            Emulator.getPluginManager().fireEvent(removedMemberEvent);
            if (removedMemberEvent.isCancelled()) return;

            // Read before the row goes: removing it already clears a favourite that was this group.
            boolean wasFavourite = user != null && user.getUserStats().guild == guildId;

            // A pending request was never counted as a member, and only members can be blocked.
            boolean wasRequest = targetMember.getRank().equals(GuildRank.REQUESTED);

            boolean memberLeft = false;
            if (block
                    && !wasRequest
                    && userId != this.client.getUser().getUserInfo().getId()) {
                if (Emulator.getGameEnvironment().getGuildManager().blockMemberRow(guild, userId)) {
                    guild.decreaseMemberCount();
                    memberLeft = true;
                }
            } else if (Emulator.getGameEnvironment().getGuildManager().removeMemberRow(guild, userId)) {
                // A withdrawn or kicked request lowers the pending requests, a member the members; only for the
                // call that really removed the row.
                if (wasRequest) guild.decreaseRequestCount();
                else {
                    guild.decreaseMemberCount();
                    memberLeft = true;
                }
            }

            if (userId != this.client.getUser().getUserInfo().getId()) {
                this.client.sendResponse(new GuildRefreshMembersListComposer(guild));
            }

            Room room = Emulator.getGameEnvironment().getRoomManager().loadRoom(guild.getRoomId());

            if (user != null) {
                user.getUserStats().removeGuild(guild.getId());
                if (user.getUserStats().guild == guildId) user.getUserStats().guild = 0;

                if (room != null) {
                    // Only this group's badge goes; a favourite of another group stays on show.
                    if (wasFavourite && user.getUserInfo().getCurrentRoom() != null && user.getRoomUnit() != null)
                        user.getUserInfo()
                                .getCurrentRoom()
                                .sendComposer(
                                        new GuildFavoriteRoomUserUpdateComposer(user.getRoomUnit(), null).compose());
                    if (user.getUserInfo().getCurrentRoom() == room) room.refreshRightsForUser(user);
                }

                user.getClient().sendResponse(new GuildInfoComposer(guild, user.getClient(), false, null));
                if (memberLeft) WiredGroupMembership.fire(user, guildId, WiredGroupMembership.CHANGE_LEFT);
            }

            if (room != null) {
                if (room.getGuildId() == guildId) {
                    room.ejectUserFurni(userId);
                }
            }
        }
    }
}
