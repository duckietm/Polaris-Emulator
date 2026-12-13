package polaris.hotel.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.economy.EconomyLedger;
import polaris.hotel.economy.EconomyMutationResult;
import polaris.hotel.economy.EconomyOperation;

/** A replayed ledger operation must not roll the online wallet back to the balance of the day it first ran. */
class LedgerWalletReplayTest {

    private static User online(int credits) {
        UserInfo info = new UserInfo(42, credits);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    @Test
    void anAppliedResultReachesTheWallet() {
        User user = online(5055);

        LedgerWalletMutation.applyCommitted(user, EconomyLedger.CREDITS, new EconomyMutationResult(5055, 5105, true));

        assertEquals(5105, user.getUserInfo().getCredits());
    }

    @Test
    void aReplayedResultLeavesTheWalletAlone() {
        User user = online(5055);

        LedgerWalletMutation.applyCommitted(user, EconomyLedger.CREDITS, new EconomyMutationResult(4855, 4905, false));

        assertEquals(5055, user.getUserInfo().getCredits());
    }

    @Test
    void aReplayedBatchLeavesTheWalletAlone() throws Exception {
        User user = online(5055);
        EconomyOperation operation = mock(EconomyOperation.class);
        when(operation.userId()).thenReturn(42);
        when(operation.currencyType()).thenReturn(EconomyLedger.CREDITS);

        try (MockedStatic<EconomyLedger> ledger = mockStatic(EconomyLedger.class)) {
            ledger.when(() -> EconomyLedger.executeBatch(anyList()))
                    .thenReturn(List.of(new EconomyMutationResult(4855, 4905, false)));

            LedgerWalletMutation.executeBatch(user, List.of(operation));
        }

        assertEquals(5055, user.getUserInfo().getCredits());
    }
}
