package polaris.hotel.rooms;

/**
 * A tile of the stacking height map as the client reads it (HeightMap and HeightMapUpdate): -1 for no tile,
 * otherwise the stack height x 256 in the low 15 bits, with bit 15 set where nothing may be stacked. Bit 15 is
 * Habbo's own (its client's {@code room.stacking_blocked_mask_bit=15}); the older bit 14 capped heights at 64,
 * below the 80 a stack may reach.
 */
public final class StackHeightCode {
    public static final short NO_TILE = -1;
    public static final int BLOCKED_BIT = 0x8000;
    public static final int HEIGHT_MASK = BLOCKED_BIT - 1;

    private StackHeightCode() {}

    public static short encode(double height, boolean blocked) {
        int raw = (int) (height * 256.0D);

        if (raw < 0) raw = 0;
        // A blocked tile at the very top must not read as "no tile" (0xFFFF).
        if (raw > HEIGHT_MASK - (blocked ? 1 : 0)) raw = HEIGHT_MASK - (blocked ? 1 : 0);

        return (short) (blocked ? (raw | BLOCKED_BIT) : raw);
    }

    public static double height(short code) {
        return code == NO_TILE ? -1 : (code & HEIGHT_MASK) / 256.0D;
    }

    public static boolean blocked(short code) {
        return code != NO_TILE && (code & BLOCKED_BIT) != 0;
    }
}
