package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.UserPrefix;
import polaris.hotel.users.customization.UserCustomizationPurchaseService;
import polaris.hotel.users.customization.UserCustomizationPurchaseService.Status;
import polaris.hotel.users.customization.UserCustomizationRepository;
import polaris.hotel.users.customization.UserCustomizationRepository.CatalogPrefixOffer;

class GivePrefixRconTest {
    private static final CatalogPrefixOffer VIP =
            new CatalogPrefixOffer(3, "VIP", "VIP", "#FF0000,#00FF00", "star", "glow", "pixel", 25, 5);

    private static GivePrefix.GivePrefixJSON payload() {
        GivePrefix.GivePrefixJSON json = new GivePrefix.GivePrefixJSON();
        json.user_id = 1;
        json.prefix_id = 3;
        return json;
    }

    private static UserCustomizationPurchaseService service(UserCustomizationRepository repository) {
        return new UserCustomizationPurchaseService(repository, List.of());
    }

    private static UserCustomizationRepository repository(Map<String, Integer> settings, List<String> blacklist)
            throws Exception {
        UserCustomizationRepository repository = mock(UserCustomizationRepository.class);
        when(repository.loadPrefixSettings()).thenReturn(settings);
        when(repository.loadPrefixBlacklist()).thenReturn(blacklist);
        when(repository.findCatalogPrefix(3)).thenReturn(Optional.of(VIP));
        when(repository.findCatalogPrefix(4)).thenReturn(Optional.empty());
        return repository;
    }

    @Test
    void needsAUserAndAShopPrefix() {
        assertNull(GivePrefix.check(payload()));

        GivePrefix.GivePrefixJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GivePrefix.check(json));

        json = payload();
        json.prefix_id = 0;
        assertEquals("invalid prefix", GivePrefix.check(json));
        json.prefix_id = -4;
        assertEquals("invalid prefix", GivePrefix.check(json));
    }

    @Test
    void aGivenShopPrefixIsTheShopsRowNotWornNotCharged() throws Exception {
        UserCustomizationRepository repository = repository(Map.of(), List.of());

        var result = service(repository).grantCatalogPrefix(7, 3, false, 0);
        UserPrefix prefix = result.prefix();

        assertEquals(Status.SUCCESS, result.status());
        assertNull(GivePrefix.refusal(result.status()));
        assertFalse(result.creditsChanged());
        assertFalse(result.currencyChanged());
        assertEquals(7, prefix.getUserId());
        assertEquals(3, prefix.getCatalogPrefixId());
        assertEquals("VIP", prefix.getText());
        assertEquals("#FF0000,#00FF00", prefix.getColor());
        assertEquals("pixel", prefix.getFont());
        assertEquals(25, prefix.getPoints());
        assertEquals(5, prefix.getPointsType());
        assertFalse(prefix.isCustom());
        assertFalse(prefix.isActive());
        verify(repository, never()).insertPrefix(any());
    }

    @Test
    void refusesWhatTheShopRefuses() throws Exception {
        UserCustomizationRepository repository = repository(Map.of("max_prefixes", 2), List.of());
        var service = service(repository);
        assertEquals(
                "prefix already owned",
                GivePrefix.refusal(service.grantCatalogPrefix(7, 3, true, 0).status()));
        assertEquals(
                "prefix not available",
                GivePrefix.refusal(service.grantCatalogPrefix(7, 4, false, 0).status()));
        assertEquals(
                "prefix limit reached",
                GivePrefix.refusal(service.grantCatalogPrefix(7, 3, false, 2).status()));

        var reserved = service(repository(Map.of(), List.of("vip"))).grantCatalogPrefix(7, 3, false, 0);
        assertEquals("prefix not available", GivePrefix.refusal(reserved.status()));
    }
}
