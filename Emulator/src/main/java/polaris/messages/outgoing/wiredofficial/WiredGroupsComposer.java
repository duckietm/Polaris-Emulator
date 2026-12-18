package polaris.messages.outgoing.wiredofficial;

import java.util.List;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildPart;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Wired group list (AIR 973, sent as 9488): {@code int n}, then per group {@code int groupId, string name, string
 * badgeCode, string primaryColor, string secondaryColor, bool favourite, int ownerId, bool hasForum}.
 */
public class WiredGroupsComposer extends MessageComposer {
    private final List<Guild> guilds;
    private final int favouriteGuildId;

    public WiredGroupsComposer(List<Guild> guilds, int favouriteGuildId) {
        this.guilds = List.copyOf(guilds);
        this.favouriteGuildId = favouriteGuildId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredGroupsComposer);
        this.response.appendInt(this.guilds.size());
        for (Guild guild : this.guilds) {
            this.response.appendInt(guild.getId());
            this.response.appendString(guild.getName());
            this.response.appendString(guild.getBadge());
            this.response.appendString(color(true, guild.getColorOne()));
            this.response.appendString(color(false, guild.getColorTwo()));
            this.response.appendBoolean(guild.getId() == this.favouriteGuildId);
            this.response.appendInt(guild.getOwnerId());
            this.response.appendBoolean(guild.hasForum());
        }
        return this.response;
    }

    private static String color(boolean symbol, int colorId) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        if (environment == null || environment.getGuildManager() == null) return "";
        GuildPart part = symbol
                ? environment.getGuildManager().getSymbolColor(colorId)
                : environment.getGuildManager().getBackgroundColor(colorId);
        return part != null && part.valueA != null ? part.valueA : "";
    }
}
