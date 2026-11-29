package polaris.hotel.economy;

/**
 * The ledger refused a debit because the balance does not cover it: nothing was written. A subclass of
 * {@link IllegalArgumentException}, so every caller that already treats a refused mutation as "not applied" keeps
 * doing so, while a caller that must tell "not enough" apart from other refusals can catch this type.
 */
public final class EconomyInsufficientFundsException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    public EconomyInsufficientFundsException(String message) {
        super(message);
    }
}
