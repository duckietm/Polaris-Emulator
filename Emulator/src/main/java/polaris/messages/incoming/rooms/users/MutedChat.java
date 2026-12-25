package polaris.messages.incoming.rooms.users;

import polaris.hotel.users.User;
import polaris.messages.outgoing.users.MutedWhisperComposer;

/** A line of a player whose account is muted: refused, and answered with the time that is left. */
final class MutedChat {
    private MutedChat() {}

    static boolean refuse(User user) {
        if (user.getUserStats().allowTalk()) return false;

        user.getClient()
                .sendResponse(new MutedWhisperComposer(user.getUserStats().remainingMuteTime()));
        return true;
    }
}
