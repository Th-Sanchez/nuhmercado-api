package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.pricing.dto.OptimizeListResponse;
import com.nuhmercado.api.pricing.dto.StoreOptimizationOptionResponse;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import com.nuhmercado.api.user.dto.UpdateUserProfileRequest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;

class ShoppingListOptimizationIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID COFFEE_ID = UUID.fromString("22222222-2222-4222-8222-000000000003");
    private static final UUID MILK_ID = UUID.fromString("22222222-2222-4222-8222-000000000009");

    private static final UUID CAMIL_5KG = UUID.fromString("33333333-3333-4333-8333-000000000001");
    private static final UUID PILAO_500G = UUID.fromString("33333333-3333-4333-8333-000000000006");
    private static final UUID ITALAC_1L = UUID.fromString("33333333-3333-4333-8333-000000000015");
    private static final UUID PARMALAT_1L = UUID.fromString("33333333-3333-4333-8333-000000000014");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldOptimizeUserBListUsingUserACommunityPricesWithPrivacyAndEffectiveCost() {
        restTemplate.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());

        HttpHeaders headersA = jsonAuthHeaders(registerUser("Optimizer User A"));
        HttpHeaders headersB = jsonAuthHeaders(registerUser("Optimizer User B"));

        // Origem de B em um ponto isolado com raio curto para avaliar apenas os 3 mercados de teste
        BigDecimal originLat = new BigDecimal("-22.000000");
        BigDecimal originLng = new BigDecimal("-45.000000");
        updateLocation(headersB, originLat, originLng, new BigDecimal("5.00"), new BigDecimal("1.50"));

        // Mercado Próximo (~0.1 km): cobertura 100%, preços mais altos
        StoreResponse nearStore = createStore(headersA, "Opt Near Store", "88111222000111",
                new BigDecimal("-22.000500"), new BigDecimal("-45.000000"));
        // Mercado Barato Distante (~2.8 km): cobertura 66.7% (falta leite -> estimado por mediana), preços menores
        StoreResponse farCheaperStore = createStore(headersA, "Opt Far Cheaper Store", "88222333000122",
                new BigDecimal("-22.020000"), new BigDecimal("-45.000000"));
        // Mercado Incompleto (~0.5 km): cobertura 33.3% (< 50% -> insufficientCoverageStores)
        StoreResponse incompleteStore = createStore(headersA, "Opt Incomplete Store", "88333444000133",
                new BigDecimal("-22.003000"), new BigDecimal("-45.000000"));

        Instant now = Instant.now();

        // Usuário A registra preços comunitários:
        // nearStore: Arroz Camil 5kg R$ 35.00, Café Pilão 500g R$ 25.00, Leite Italac 1L R$ 6.00 (total 66.00)
        postPrice(headersA, nearStore.id(), CAMIL_5KG, "35.00", now.minus(Duration.ofDays(1)));
        postPrice(headersA, nearStore.id(), PILAO_500G, "25.00", now.minus(Duration.ofDays(2)));
        postPrice(headersA, nearStore.id(), ITALAC_1L, "6.00", now.minus(Duration.ofDays(1)));
        postPrice(headersA, nearStore.id(), PARMALAT_1L, "8.00", now.minus(Duration.ofDays(1))); // mais caro

        // farCheaperStore: Arroz Camil 5kg R$ 25.00, Café Pilão 500g R$ 15.00; SEM leite vigente (expirado 50d)
        postPrice(headersA, farCheaperStore.id(), CAMIL_5KG, "25.00", now.minus(Duration.ofDays(1)));
        postPrice(headersA, farCheaperStore.id(), PILAO_500G, "15.00", now.minus(Duration.ofDays(1)));
        postPrice(headersA, farCheaperStore.id(), ITALAC_1L, "2.00", now.minus(Duration.ofDays(50))); // expirado!

        // incompleteStore: apenas Leite Italac 1L R$ 4.00 (1/3 = 33.3%)
        postPrice(headersA, incompleteStore.id(), ITALAC_1L, "4.00", now.minus(Duration.ofDays(1)));

        // Lista de A (privada - B NÃO pode otimizar!)
        UUID listAId = createList(headersA, "Lista Privada de A");

        // Lista mista de B
        UUID listBId = createList(headersB, "Lista Familiar de B");
        addItem(headersB, listBId, RICE_ID, "5", "kg", PreferenceMode.SPECIFIC_BRANDS, List.of("Camil"), null);
        addItem(headersB, listBId, COFFEE_ID, "500", "g", PreferenceMode.SPECIFIC_VARIANT, null, PILAO_500G);
        addItem(headersB, listBId, MILK_ID, "1", "L", PreferenceMode.CHEAPEST, null, null);

        // Privacidade: Usuário B recebe 404 ao tentar otimizar lista do Usuário A
        ResponseEntity<String> forbidden = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listAId + "/optimize",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                String.class
        );
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // 1) Com costPerKm=0 -> vence farCheaperStore (itens: 25 + 15 + mediana(6,4)=5 -> 45.00 vs 66.00)
        ResponseEntity<OptimizeListResponse> zeroTravelRes = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listBId + "/optimize?costPerKm=0&timePenaltyPerMin=0",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                OptimizeListResponse.class
        );
        assertThat(zeroTravelRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        OptimizeListResponse zeroTravel = zeroTravelRes.getBody();
        assertThat(zeroTravel.eligibleStores()).hasSize(2);
        assertThat(zeroTravel.insufficientCoverageStores()).hasSize(1);
        assertThat(zeroTravel.insufficientCoverageStores().get(0).storeId()).isEqualTo(incompleteStore.id());
        assertThat(zeroTravel.bestStore().storeId()).isEqualTo(farCheaperStore.id());
        assertThat(zeroTravel.bestStore().itemsSubtotal()).isEqualByComparingTo("45.00");
        assertThat(zeroTravel.bestStore().estimatedItemsCount()).isEqualTo(1);
        assertThat(zeroTravel.bestStore().items())
                .filteredOn(i -> i.canonicalProductId().equals(MILK_ID))
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.status()).isEqualTo(BasketItemPricingStatus.ESTIMATED);
                    assertThat(i.estimated()).isTrue();
                    assertThat(i.calculatedPrice()).isEqualByComparingTo("5.00");
                });
        assertThat(zeroTravel.savingsVsWorst()).isEqualByComparingTo("21.00");

        // Confere frescor HIGH no item real de nearStore
        StoreOptimizationOptionResponse nearOption = zeroTravel.eligibleStores().stream()
                .filter(s -> s.storeId().equals(nearStore.id()))
                .findFirst()
                .orElseThrow();
        assertThat(nearOption.matchedItemsCount()).isEqualTo(3);
        assertThat(nearOption.items())
                .allMatch(i -> i.freshness() == PriceFreshness.HIGH);

        // 2) Com costPerKm=10.00 -> distância (~5.56km ida e volta = ~R$ 55.60) faz nearStore vencer!
        ResponseEntity<OptimizeListResponse> highTravelRes = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listBId + "/optimize?costPerKm=10&timePenaltyPerMin=0",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                OptimizeListResponse.class
        );
        assertThat(highTravelRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(highTravelRes.getBody().bestStore().storeId()).isEqualTo(nearStore.id());
        assertThat(highTravelRes.getBody().savingsVsWorst()).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    void shouldRecommendTwoStoreSplitWhenNetSavingsExceedMinSplitSavingsThreshold() {
        restTemplate.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());

        HttpHeaders headersA = jsonAuthHeaders(registerUser("Split User A"));
        HttpHeaders headersB = jsonAuthHeaders(registerUser("Split User B"));

        BigDecimal originLat = new BigDecimal("-22.100000");
        BigDecimal originLng = new BigDecimal("-45.100000");
        updateLocation(headersB, originLat, originLng, new BigDecimal("5.00"), new BigDecimal("1.50"));

        StoreResponse storeRiceCheap = createStore(headersA, "Split Store Rice", "88444555000144",
                new BigDecimal("-22.101000"), new BigDecimal("-45.100000"));
        StoreResponse storeCoffeeCheap = createStore(headersA, "Split Store Coffee", "88555666000155",
                new BigDecimal("-22.102000"), new BigDecimal("-45.100000"));

        Instant now = Instant.now();
        // Mercado 1: Arroz R$ 20,00 | Café R$ 55,00 (total R$ 75,00)
        postPrice(headersA, storeRiceCheap.id(), CAMIL_5KG, "20.00", now);
        postPrice(headersA, storeRiceCheap.id(), PILAO_500G, "55.00", now);
        // Mercado 2: Arroz R$ 50,00 | Café R$ 15,00 (total R$ 65,00)
        postPrice(headersA, storeCoffeeCheap.id(), CAMIL_5KG, "50.00", now);
        postPrice(headersA, storeCoffeeCheap.id(), PILAO_500G, "15.00", now);

        UUID listId = createList(headersB, "Lista Split");
        addItem(headersB, listId, RICE_ID, "5", "kg", PreferenceMode.SPECIFIC_BRANDS, List.of("Camil"), null);
        addItem(headersB, listId, COFFEE_ID, "500", "g", PreferenceMode.SPECIFIC_VARIANT, null, PILAO_500G);

        // Split: Arroz R$ 20 + Café R$ 15 = R$ 35 + pequena rota (~R$ 0,80) -> economia ~R$ 29+
        ResponseEntity<OptimizeListResponse> recRes = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/optimize?costPerKm=1.50&minSplitSavings=10.00",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                OptimizeListResponse.class
        );
        assertThat(recRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        OptimizeListResponse rec = recRes.getBody();
        assertThat(rec.bestSplitOption()).isNotNull();
        assertThat(rec.bestSplitOption().recommended()).isTrue();
        assertThat(rec.bestSplitOption().stops()).hasSize(2);
        assertThat(rec.bestSplitOption().stops()).allSatisfy(s -> assertThat(s.itemsCount()).isEqualTo(1));
        assertThat(rec.bestSplitOption().itemsSubtotal()).isEqualByComparingTo("35.00");
        assertThat(rec.bestSplitOption().totalRouteDistanceKm()).isGreaterThan(BigDecimal.ZERO);
        assertThat(rec.bestSplitOption().savingsVsBestSingleStore()).isGreaterThanOrEqualTo(new BigDecimal("10.00"));

        // Com minSplitSavings=100.00 -> não recomenda dividir
        ResponseEntity<OptimizeListResponse> notRecRes = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/optimize?costPerKm=1.50&minSplitSavings=100.00",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                OptimizeListResponse.class
        );
        assertThat(notRecRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(notRecRes.getBody().bestSplitOption()).isNotNull();
        assertThat(notRecRes.getBody().bestSplitOption().recommended()).isFalse();
    }

    private void updateLocation(
            HttpHeaders headers, BigDecimal lat, BigDecimal lng, BigDecimal radius, BigDecimal costPerKm
    ) {
        UpdateUserProfileRequest req = new UpdateUserProfileRequest(null, lat, lng, costPerKm, BigDecimal.ZERO, radius, null);
        ResponseEntity<String> res = restTemplate.exchange(
                "/api/v1/users/me", HttpMethod.PATCH, new HttpEntity<>(req, headers), String.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private StoreResponse createStore(HttpHeaders headers, String name, String cnpj, BigDecimal lat, BigDecimal lng) {
        CreateStoreRequest req = new CreateStoreRequest(name, "Opt Chain", cnpj, "Rua Opt, 1", "São Caetano do Sul", "SP", lat, lng);
        ResponseEntity<StoreResponse> res = restTemplate.exchange(
                "/api/v1/stores", HttpMethod.POST, new HttpEntity<>(req, headers), StoreResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return res.getBody();
    }

    private void postPrice(HttpHeaders headers, UUID storeId, UUID variantId, String price, Instant observedAt) {
        ManualPriceObservationRequest req = new ManualPriceObservationRequest(
                storeId, variantId, new BigDecimal(price), false, observedAt
        );
        ResponseEntity<String> res = restTemplate.exchange(
                "/api/v1/pricing/observations/manual", HttpMethod.POST, new HttpEntity<>(req, headers), String.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private UUID createList(HttpHeaders headers, String name) {
        ResponseEntity<ShoppingListSummaryResponse> res = restTemplate.exchange(
                "/api/v1/shopping-lists", HttpMethod.POST, new HttpEntity<>(new CreateShoppingListRequest(name), headers),
                ShoppingListSummaryResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return res.getBody().id();
    }

    private void addItem(
            HttpHeaders headers,
            UUID listId,
            UUID canonicalId,
            String qty,
            String unit,
            PreferenceMode mode,
            List<String> brands,
            UUID variantId
    ) {
        AddShoppingListItemRequest req = new AddShoppingListItemRequest(
                canonicalId, new BigDecimal(qty), unit, mode, brands, variantId
        );
        ResponseEntity<String> res = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items", HttpMethod.POST, new HttpEntity<>(req, headers), String.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private String registerUser(String name) {
        String email = "opt-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/v1/auth/register", new RegisterRequest(name, email, "SenhaForte123!"), AuthResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return res.getBody().accessToken();
    }

    private HttpHeaders jsonAuthHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
