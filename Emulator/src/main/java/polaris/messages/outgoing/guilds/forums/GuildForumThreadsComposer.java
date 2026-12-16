package polaris.messages.outgoing.guilds.forums;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.forums.ForumThread;
import polaris.hotel.guilds.forums.ForumThreadState;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;
import polaris.messages.outgoing.handshake.ConnectionErrorComposer;

public class GuildForumThreadsComposer extends MessageComposer {
    public final Guild guild;
    public final int index;
    private final boolean staff;
    private final boolean groupAdmin;
    private final int readerId;

    /** Every thread, hidden ones too: for callers that do not know who reads the list. */
    public GuildForumThreadsComposer(Guild guild, int index) {
        this(guild, index, true, true);
    }

    /** The threads this reader may see: hidden threads only for staff or group admins (ForumThreadState). */
    public GuildForumThreadsComposer(Guild guild, int index, boolean staff, boolean groupAdmin) {
        this(guild, index, staff, groupAdmin, 0);
    }

    /** As above, with each thread's unread count for this reader. */
    public GuildForumThreadsComposer(Guild guild, int index, boolean staff, boolean groupAdmin, int readerId) {
        this.guild = guild;
        this.index = index;
        this.staff = staff;
        this.groupAdmin = groupAdmin;
        this.readerId = readerId;
    }

    @Override
    protected ServerMessage composeInternal() {
        ArrayList<ForumThread> threads;

        try {
            threads = new ArrayList<>(ForumThread.getByGuildId(guild.getId()));
        } catch (Exception _) {
            return new ConnectionErrorComposer(500).compose();
        }

        // Hidden threads were listed to every reader, though their posts were refused.
        threads.removeIf(thread -> !ForumThreadState.visibleTo(thread.getState(), this.staff, this.groupAdmin));
        threads.sort(Comparator.comparingInt(o -> o.isPinned() ? Integer.MAX_VALUE : o.getUpdatedAt()));
        Collections.reverse(threads);

        int lastSeenAt = this.readerId > 0
                ? GuildForumDataComposer.getLastSeenAt(this.readerId, this.guild.getId())
                : Integer.MAX_VALUE;
        Iterator<ForumThread> it = threads.iterator();
        // The threads of this page: counting from the start announced 20 on page 2 of a 25-thread forum while 5
        // followed, and the client read past the end of the packet.
        int count = pageSize(threads.size(), this.index);

        this.response.init(Outgoing.GuildForumThreadsComposer);
        this.response.appendInt(this.guild.getId());
        this.response.appendInt(this.index);
        this.response.appendInt(count);

        for (int i = 0; i < index; i++) {
            if (!it.hasNext()) break;

            it.next();
        }

        for (int i = 0; i < count; i++) {
            if (!it.hasNext()) break;

            it.next().serialize(this.response, lastSeenAt);
        }

        return this.response;
    }

    static int pageSize(int threads, int index) {
        return Math.max(0, Math.min(threads - Math.max(0, index), 20));
    }

    public Guild getGuild() {
        return guild;
    }

    public int getIndex() {
        return index;
    }
}
