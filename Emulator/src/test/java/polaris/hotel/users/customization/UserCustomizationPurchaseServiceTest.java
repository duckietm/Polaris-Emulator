package polaris.hotel.users.customization;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.users.LedgerWalletMutation;
import polaris.hotel.users.User;
import polaris.hotel.users.UserPrefix;
import polaris.hotel.users.customization.UserCustomizationPurchaseService.CustomPrefixRequest;

class UserCustomizationPurchaseServiceTest {

    @Test
    void validationAndUnavailableOffersReturnApplicationResults() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of());
        when(repository.findCatalogPrefix(17)).thenReturn(Optional.empty());
        when(repository.findNickIcon("star")).thenReturn(Optional.empty());
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getInventory().getPrefixesComponent().getPrefixes()).thenReturn(List.of());
        when(user.getInventory().getPrefixesComponent().getPrefixByCatalogId(17))
                .thenReturn(null);
        when(user.getInventory().getNickIconsComponent().getNickIconByKey("star"))
                .thenReturn(null);
        when(user.getUserInfo().getRank().getId()).thenReturn(1);

        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());
        var invalidPrefix =
                service.purchaseCustomPrefix(user, new CustomPrefixRequest("bad\nprefix", "#FFFFFF", "", "", ""));
        var missingPrefix = service.purchaseCatalogPrefix(user, 17);
        var missingIcon = service.purchaseNickIcon(user, "star");

        assertAll(
                () -> assertEquals(UserCustomizationPurchaseService.Status.FAILURE, invalidPrefix.status()),
                () -> assertEquals("Prefix text contains invalid characters.", invalidPrefix.message()),
                () -> assertEquals(UserCustomizationPurchaseService.Status.UNAVAILABLE, missingPrefix.status()),
                () -> assertEquals(UserCustomizationPurchaseService.Status.FAILURE, missingIcon.status()),
                () -> assertEquals("This nick icon is not available.", missingIcon.message()));
    }

    @Test
    void blacklistedWordsBlockPurchasedPrefixesButNotStaffGrants() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of());
        when(repository.loadPrefixBlacklist()).thenReturn(List.of("admin"));
        User user = userWithRank(1);
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        var purchase = service.purchaseCustomPrefix(user, new CustomPrefixRequest("ÁDMIN", "#FFFFFF", "", "", ""));
        String grant = service.grantedPrefixFailure(user, "ADMIN", "#FFFFFF", "", "");

        assertAll(
                () -> assertEquals(UserCustomizationPurchaseService.Status.FAILURE, purchase.status()),
                () -> assertEquals("This prefix contains a blocked word.", purchase.message()),
                () -> assertNull(grant));
        verify(repository, never()).insertPrefix(any());
    }

    @Test
    void textLimitNeverExceedsTheColumnWidth() {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of("max_length", 80));
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        var result = service.purchaseCustomPrefix(
                userWithRank(1), new CustomPrefixRequest("x".repeat(51), "#FFFFFF", "", "", ""));

        assertEquals("Prefix text is invalid or too long (max 50 characters).", result.message());
    }

    @Test
    void aSafetyLockedAccountBuysNoPrefixAndNoIcon() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of());
        when(repository.findCatalogPrefix(17))
                .thenReturn(Optional.of(new UserCustomizationRepository.CatalogPrefixOffer(
                        17, "Shop", "VIP", "#FFFFFF", "", "", "", 0, 5)));
        when(repository.findNickIcon("star"))
                .thenReturn(Optional.of(new UserCustomizationRepository.NickIconOffer("star", 0, 5, true)));
        User user = userWithRank(1);
        when(user.getUserInfo().getCredits()).thenReturn(100);
        when(user.getInventory().getNickIconsComponent().getNickIconByKey("star"))
                .thenReturn(null);
        when(user.refusesPurchaseWhileSafetyLocked()).thenReturn(true);
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        for (var result : List.of(
                service.purchaseCustomPrefix(user, new CustomPrefixRequest("VIP", "#FFFFFF", "", "", "")),
                service.purchaseCatalogPrefix(user, 17),
                service.purchaseNickIcon(user, "star"))) {
            assertEquals(UserCustomizationPurchaseService.Status.FAILURE, result.status());
            assertEquals("Your account has a safety lock.", result.message());
        }
        verify(repository, never()).insertPrefix(any());
        verify(repository, never()).insertNickIcon(anyInt(), any());
    }

    @Test
    void failedInsertEndsThePurchaseBeforeAnyDebit() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of("price_credits", 5));
        doThrow(new SQLException("column too short")).when(repository).insertPrefix(any());
        User user = userWithRank(1);
        when(user.getUserInfo().getCredits()).thenReturn(100);
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        try (MockedStatic<LedgerWalletMutation> ledger = mockStatic(LedgerWalletMutation.class)) {
            var result = service.purchaseCustomPrefix(user, new CustomPrefixRequest("VIP", "#FFFFFF", "", "", ""));

            assertAll(
                    () -> assertEquals(UserCustomizationPurchaseService.Status.FAILURE, result.status()),
                    () -> assertEquals("Unable to complete the purchase.", result.message()));
            ledger.verifyNoInteractions();
        }
    }

    @Test
    void failedDebitRemovesTheStoredPrefix() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of("price_credits", 5));
        User user = userWithRank(1);
        when(user.getUserInfo().getCredits()).thenReturn(100);
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        try (MockedStatic<LedgerWalletMutation> ledger = mockStatic(LedgerWalletMutation.class)) {
            ledger.when(() -> LedgerWalletMutation.executeBatch(any(), any()))
                    .thenThrow(new IllegalArgumentException("insufficient"));

            var result = service.purchaseCustomPrefix(user, new CustomPrefixRequest("VIP", "#FFFFFF", "", "", ""));

            assertEquals("Not enough currency.", result.message());
        }
        verify(repository).insertPrefix(any());
        verify(repository).deletePrefix(anyInt(), anyInt());
    }

    @Test
    void nickIconRowIsStoredBeforeThePointsAreTaken() throws Exception {
        UserCustomizationRepository repository = nickIconRepository();
        when(repository.insertNickIcon(7, "star")).thenReturn(41);
        User user = nickIconBuyer();
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        try (MockedStatic<LedgerWalletMutation> ledger = mockStatic(LedgerWalletMutation.class)) {
            var result = service.purchaseNickIcon(user, "star");

            assertAll(
                    () -> assertEquals(UserCustomizationPurchaseService.Status.SUCCESS, result.status()),
                    () -> assertEquals(41, result.nickIcon().getId()),
                    () -> assertEquals("star", result.nickIcon().getIconKey()));
            ledger.verify(() -> LedgerWalletMutation.execute(any(), any()));
        }
        verify(repository, never()).deleteNickIcon(anyInt(), anyInt());
    }

    @Test
    void failedNickIconInsertTakesNoPoints() throws Exception {
        UserCustomizationRepository repository = nickIconRepository();
        when(repository.insertNickIcon(7, "star")).thenThrow(new SQLException("pool timeout"));
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        try (MockedStatic<LedgerWalletMutation> ledger = mockStatic(LedgerWalletMutation.class)) {
            var result = service.purchaseNickIcon(nickIconBuyer(), "star");

            assertEquals("Unable to complete the purchase.", result.message());
            ledger.verifyNoInteractions();
        }
    }

    @Test
    void failedNickIconDebitRemovesTheStoredRow() throws Exception {
        UserCustomizationRepository repository = nickIconRepository();
        when(repository.insertNickIcon(7, "star")).thenReturn(41);
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        try (MockedStatic<LedgerWalletMutation> ledger = mockStatic(LedgerWalletMutation.class)) {
            ledger.when(() -> LedgerWalletMutation.execute(any(), any())).thenThrow(new SQLException("deadlock"));

            var result = service.purchaseNickIcon(nickIconBuyer(), "star");

            assertEquals(UserCustomizationPurchaseService.Status.FAILURE, result.status());
        }
        verify(repository).deleteNickIcon(41, 7);
    }

    private static UserCustomizationRepository nickIconRepository() throws SQLException {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.findNickIcon("star"))
                .thenReturn(Optional.of(new UserCustomizationRepository.NickIconOffer("star", 10, 5, true)));
        return repository;
    }

    private static User nickIconBuyer() {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getInventory().getNickIconsComponent().getNickIconByKey("star"))
                .thenReturn(null);
        when(user.getUserInfo().getId()).thenReturn(7);
        when(user.getUserInfo().getCurrencyAmount(5)).thenReturn(100);
        return user;
    }

    @Test
    void freePurchaseStoresThePrefixAndReturnsIt() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of("price_credits", 0, "font_price_credits", 0));
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        var result =
                service.purchaseCustomPrefix(userWithRank(1), new CustomPrefixRequest("VIP", "#FFFFFF", "", "", ""));

        assertEquals(UserCustomizationPurchaseService.Status.SUCCESS, result.status());
        verify(repository).insertPrefix(result.prefix());
    }

    @Test
    void catalogPurchaseFollowsTheRankAndCountLimits() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of("min_rank_to_buy", 3, "max_prefixes", 1));
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());
        User lowRank = userWithRank(1);
        User full = userWithRank(5);
        when(full.getInventory().getPrefixesComponent().getPrefixes()).thenReturn(List.of(mock(UserPrefix.class)));

        var rankResult = service.purchaseCatalogPrefix(lowRank, 17);
        var limitResult = service.purchaseCatalogPrefix(full, 17);

        assertAll(
                () -> assertEquals("Your rank is too low to purchase prefixes.", rankResult.message()),
                () -> assertEquals("You already own the maximum number of prefixes (1).", limitResult.message()));
        verify(repository, never()).findCatalogPrefix(17);
    }

    @Test
    void catalogOfferWithAReservedWordIsNotSold() throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(Map.of());
        when(repository.loadPrefixBlacklist()).thenReturn(List.of("staff"));
        when(repository.findCatalogPrefix(17))
                .thenReturn(Optional.of(new UserCustomizationRepository.CatalogPrefixOffer(
                        17, "Staff Pick", "St\u00e1ff", "#3B82F6", "*", "cartoon", "", 20, 0)));
        UserCustomizationPurchaseService service = new UserCustomizationPurchaseService(repository, List.of());

        var result = service.purchaseCatalogPrefix(userWithRank(1), 17);

        assertEquals(UserCustomizationPurchaseService.Status.UNAVAILABLE, result.status());
        verify(repository, never()).insertPrefix(any());
    }

    @Test
    void reservedPrefixIgnoresCaseAccentsAndInvisibleCharacters() {
        List<String> blacklist = List.of("staff", "admin");

        assertAll(
                () -> assertEquals(true, UserCustomizationPurchaseService.isReservedPrefix("(STAFF)", blacklist)),
                () -> assertEquals(
                        true, UserCustomizationPurchaseService.isReservedPrefix("Ad\u200Bm\u00ecn", blacklist)),
                () -> assertEquals(false, UserCustomizationPurchaseService.isReservedPrefix("VIP", blacklist)),
                () -> assertEquals(false, UserCustomizationPurchaseService.isReservedPrefix("Staff", List.of())));
    }

    private static User userWithRank(int rank) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getInventory().getPrefixesComponent().getPrefixes()).thenReturn(List.of());
        when(user.getInventory().getPrefixesComponent().getPrefixByCatalogId(17))
                .thenReturn(null);
        when(user.getUserInfo().getRank().getId()).thenReturn(rank);
        when(user.getUserInfo().getId()).thenReturn(7);
        return user;
    }
}
