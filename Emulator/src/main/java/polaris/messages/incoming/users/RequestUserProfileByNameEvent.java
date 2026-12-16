package polaris.messages.incoming.users;

import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.users.UserProfileComposer;

/**
 * AIR GetExtendedProfileByName (2249): the profile behind a name, as the "friendbar/user/&lt;name&gt;" link asks for it
 * (the Builders Club "visit denied" bubble names the owner that way). Same answer as RequestUserProfileEvent.
 */
public class RequestUserProfileByNameEvent extends MessageHandler {
    static final int MAX_USERNAME_LENGTH = 64;

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        String username = this.packet.readString();

        if (!isLookupName(username)) return;

        User user = RequestUserProfileEvent.users().getUser(username);
        if (user != null) {
            this.client.sendResponse(new UserProfileComposer(user, this.client));
            return;
        }

        UserInfo offline = UserManager.getOfflineUserInfo(username);
        if (offline != null) this.client.sendResponse(new UserProfileComposer(offline, this.client));
    }

    static boolean isLookupName(String username) {
        return username != null && !username.isBlank() && username.length() <= MAX_USERNAME_LENGTH;
    }
}
