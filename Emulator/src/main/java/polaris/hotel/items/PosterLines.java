package polaris.hotel.items;

/** A list of furni lines that knows which poster each line is about, where the lines themselves only name the furni. */
public interface PosterLines {
    /** The poster id of the line at {@code index}, or an empty text when it is no poster. */
    String posterId(int index);
}
