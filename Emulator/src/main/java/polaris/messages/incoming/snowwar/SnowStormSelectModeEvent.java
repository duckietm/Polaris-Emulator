package polaris.messages.incoming.snowwar;

import polaris.hotel.games.snowwar.SnowWarManager;
import polaris.messages.incoming.MessageHandler;

public class SnowStormSelectModeEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getUser() == null) {
            return;
        }

        SnowWarManager manager = SnowWarManager.getInstance();
        int userId = this.client.getUser().getUserInfo().getId();
        if (!manager.allowPacket(userId)) {
            return;
        }

        if (!SnowWarPacket.hasInts(this.packet.bytesAvailable(), 1)) {
            SnowWarPacket.reject(userId, "select mode", "unexpected payload length");
            return;
        }
        manager.selectMode(this.client.getUser(), this.packet.readInt());
    }
}
