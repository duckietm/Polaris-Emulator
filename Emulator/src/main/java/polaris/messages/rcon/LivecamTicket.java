package polaris.messages.rcon;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import jakarta.validation.constraints.Positive;
import polaris.hotel.livecam.LivecamRuntime;
import polaris.hotel.livecam.LivecamService;

/**
 * CMS: a one-time livecam ticket for a signed-in CMS user ({@code livecamticket}, {@code {"user_id": 123}}). The
 * message is JSON: {@code {"ticket": "livecam.…"}}. The viewer page logs in with it once, within the ticket time
 * ({@code hotel.livecam.ticket.ttl.seconds}). Refused while the livecam is off or too many tickets wait.
 */
public class LivecamTicket extends RCONMessage<LivecamTicket.JSONLivecamTicket> {
    public LivecamTicket() {
        super(JSONLivecamTicket.class);
    }

    @Override
    public void handle(Gson gson, JSONLivecamTicket json) {
        LivecamService service = LivecamRuntime.service();
        String ticket = service != null ? service.issueTicket(json.user_id) : null;
        if (ticket == null) {
            this.status = STATUS_ERROR;
            this.message = "The livecam is off or too many tickets are waiting";
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("ticket", ticket);
        this.message = gson.toJson(body);
    }

    public static class JSONLivecamTicket {
        @Positive(message = "invalid user")
        public int user_id;
    }
}
