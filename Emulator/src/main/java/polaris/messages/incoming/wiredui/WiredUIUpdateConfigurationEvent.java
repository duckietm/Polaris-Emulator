package polaris.messages.incoming.wiredui;

import polaris.hotel.wiredui.WiredUIData;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.incoming.MessageHandler;

/** Wired UI update configuration (AIR 2196): a window's new configuration; answered with 3596. */
public class WiredUIUpdateConfigurationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        WiredUIData data = WiredUIData.read(this.packet);
        WiredUISupport.updateConfiguration(this.currentRoom(), this.client.getUser(), data);
    }

    /** One save every 200 ms, as for the wired boxes. */
    @Override
    public int getRatelimit() {
        return 200;
    }
}
