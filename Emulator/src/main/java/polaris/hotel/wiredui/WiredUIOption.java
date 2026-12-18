package polaris.hotel.wiredui;

/** One choice of a cutscene options window: its id (empty means its 1-based position) and its text. */
public record WiredUIOption(String id, String text) {
    public WiredUIOption {
        id = id == null ? "" : id;
        text = text == null ? "" : text;
    }
}
