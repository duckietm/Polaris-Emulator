package polaris.messages.incoming.communitygoals;

import polaris.Emulator;
import polaris.hotel.communitygoals.CommunityGoalManager;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.hotelview.HotelViewCommunityGoalComposer;
import polaris.messages.outgoing.hotelview.HotelViewHideCommunityVoteButtonComposer;

/**
 * AIR 13 CommunityGoalVote (3536): one vote option id. The answer is the
 * "hide the vote button" packet (1435) the client reads as the acknowledgement. A vote
 * that counted is followed by the new {@code CommunityGoalProgress} (2525), so the needle moves.
 */
public class CommunityGoalVoteEvent extends MessageHandler {

    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() {
        User user = this.client.getUser();
        int optionId = this.packet.readInt();

        if (user == null) return;

        CommunityGoalManager manager = Emulator.getGameEnvironment().getCommunityGoalManager();
        int userId = user.getUserInfo().getId();
        boolean accepted = manager.vote(userId, optionId);

        this.client.sendResponse(new HotelViewHideCommunityVoteButtonComposer(accepted));

        if (accepted) this.client.sendResponse(new HotelViewCommunityGoalComposer(manager.getProgress(userId)));
    }
}
