package polaris.messages.incoming.wiredofficial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.wiredofficial.WiredGroupsComposer;

/**
 * Wired group list request (AIR 1942, no fields): the groups the player is a member of, for the group membership
 * trigger's editor. Answered with {@link WiredGroupsComposer}.
 */
public class GetWiredGroupsEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        if (environment == null || environment.getGuildManager() == null) return;
        List<Guild> guilds = new ArrayList<>();
        for (int guildId : this.client.getUser().getUserStats().guilds) {
            if (guildId <= 0) continue;
            Guild guild = environment.getGuildManager().getGuild(guildId);
            if (guild != null && !guilds.contains(guild)) guilds.add(guild);
        }
        guilds.sort(Comparator.comparingInt(Guild::getId));
        this.client.sendResponse(
                new WiredGroupsComposer(guilds, this.client.getUser().getUserStats().guild));
    }
}
