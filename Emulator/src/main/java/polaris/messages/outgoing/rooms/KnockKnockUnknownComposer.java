package polaris.messages.outgoing.rooms;

import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;

/**
 * An old doorbell packet (header 478) that no current client reads and Polaris never sends. Kept only so plugins
 * built against it still load; use {@link DoorbellAddUserComposer} for the
 * doorbell instead.
 *
 * @deprecated no client handles header 478.
 */
@Deprecated
public class KnockKnockUnknownComposer extends MessageComposer {
    /** The pre-production header this packet was written with. */
    private static final int LEGACY_HEADER = 478;

    private final User user;

    public KnockKnockUnknownComposer(User user) {
        this.user = user;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(LEGACY_HEADER);
        this.response.appendString(this.user.getUserInfo().getUsername());
        this.response.appendInt(this.user.getUserInfo().getId());
        return this.response;
    }
}
