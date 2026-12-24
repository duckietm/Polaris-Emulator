package polaris.messages.outgoing.friends;

import polaris.hotel.messenger.history.MessengerStoredMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public final class MessengerMessageAckComposer extends MessageComposer {
    private final int confirmationId;
    private final MessengerStoredMessage message;
    private final int filteredFor;
    private final String typed;

    public MessengerMessageAckComposer(int confirmationId, MessengerStoredMessage message) {
        this(confirmationId, message, 0, "");
    }

    private MessengerMessageAckComposer(
            int confirmationId, MessengerStoredMessage message, int filteredFor, String typed) {
        this.confirmationId = confirmationId;
        this.message = message;
        this.filteredFor = filteredFor;
        this.typed = typed;
    }

    /**
     * Tells the sender of a console line what the word filter made of it. It confirms no numbered message
     * (confirmation 0), so a client that does not read the added fields ignores it.
     */
    public static MessengerMessageAckComposer filtered(int senderId, int friendId, String typed, String shown) {
        return new MessengerMessageAckComposer(
                0,
                new MessengerStoredMessage(0, 0, senderId, 0, shown, "", System.currentTimeMillis() / 1000),
                friendId,
                typed);
    }

    @Override
    protected ServerMessage composeInternal() {
        response.init(Outgoing.MessengerMessageAckComposer);
        response.appendInt(confirmationId);
        response.appendInt(Math.toIntExact(message.conversationId()));
        response.appendInt(Math.toIntExact(message.id()));
        response.appendInt(Math.toIntExact(message.createdAt()));
        response.appendInt(filteredFor);
        response.appendString(typed);
        response.appendString(filteredFor == 0 ? "" : message.message());
        return response;
    }
}
