package polaris.hotel.wiredui;

/**
 * The configuration one Wired UI furni holds: loaded from its {@code wired_data}, replaced by a valid save and
 * written back. The window type is the furni's own and never changes.
 */
public final class WiredUIConfiguration {
    private final int type;
    private WiredUIData data;
    private long version;
    private final WriteGate gate = new WriteGate();

    private WiredUIConfiguration(int type, WiredUIData data) {
        this.type = type;
        this.data = data;
    }

    /** The configuration stored as {@code wiredData} (blank or unreadable: a new window) for a furni of {@code type}. */
    public static WiredUIConfiguration load(String wiredData, int type) {
        return new WiredUIConfiguration(type, WiredUIData.fromJson(wiredData, 0, type));
    }

    public int type() {
        return this.type;
    }

    /** A copy of the window, for furni {@code furniId}. */
    public synchronized WiredUIData current(int furniId) {
        return this.data.withFurniId(furniId);
    }

    /** What is written to {@code wired_data}. */
    public synchronized String toJson() {
        return this.data.toJson();
    }

    /** Takes a validated save and writes it to the furni's row. */
    synchronized void replace(WiredUIData saved, int itemId, boolean persist) {
        this.data = saved.normalized();
        this.data.furniId = 0;
        long next = ++this.version;
        if (persist) WiredUIRepository.save(itemId, this.data.toJson(), next, this.gate);
    }

    /** The writes of this furni's row, in save order; its own lock, so a slow write never holds up a read. */
    private static final class WriteGate implements WiredUIRepository.VersionGate {
        private long written;

        @Override
        public synchronized boolean mayWrite(long candidate) {
            return candidate > this.written;
        }

        @Override
        public synchronized void written(long candidate) {
            this.written = Math.max(this.written, candidate);
        }
    }
}
