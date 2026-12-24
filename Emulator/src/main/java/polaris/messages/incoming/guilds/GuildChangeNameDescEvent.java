package polaris.messages.incoming.guilds;

import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildDetailsNotice;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.messages.incoming.MessageHandler;
import polaris.plugin.events.guilds.GuildChangedNameEvent;

public class GuildChangeNameDescEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int guildId = this.packet.readInt();

        if (!GuildInputGuard.isPositiveId(guildId)) {
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        Guild guild = environment.getGuildManager().getGuild(guildId);

        if (guild != null) {
            if (guild.getOwnerId() == this.client.getUser().getUserInfo().getId()
                    || this.client.getUser().hasPermission(Permission.ACC_GUILD_ADMIN)) {
                String newName = environment.getWordFilter().filter(this.packet.readString(), this.client.getUser());
                String newDesc = environment.getWordFilter().filter(this.packet.readString(), this.client.getUser());

                if (!GuildInputLimits.isValidGuildName(newName) || !GuildInputLimits.isValidGuildDescription(newDesc))
                    return;

                GuildChangedNameEvent nameEvent = new GuildChangedNameEvent(guild, newName, newDesc);
                Emulator.getPluginManager().fireEvent(nameEvent);

                if (nameEvent.isCancelled()) return;

                if (guild.getName().equals(nameEvent.name)
                        && guild.getDescription().equals(nameEvent.description)) return;

                if (!GuildInputLimits.isValidGuildName(nameEvent.name)
                        || !GuildInputLimits.isValidGuildDescription(nameEvent.description)) return;

                guild.setName(nameEvent.name);
                guild.setDescription(nameEvent.description);
                guild.needsUpdate = true;
                guild.run();

                Room room = environment.getRoomManager().getRoom(guild.getRoomId());

                if (room != null && !room.getCurrentUsers().isEmpty()) {
                    room.refreshGuild(guild);
                }
                GuildDetailsNotice.send(environment, guild);
            }
        }
    }
}
