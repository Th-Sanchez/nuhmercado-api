package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.pricing.dto.PriceOfferResponse;
import com.nuhmercado.api.pricing.dto.ProductOffersResponse;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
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

class CommunityPricingIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID COFFEE_ID = UUID.fromString("22222222-2222-4222-8222-000000000003");
    private static final UUID PILAO_500G_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000006");
    private static final UUID MELITTA_500G_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000007");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldShareAnonymousActiveOffersAcrossUsersAndFilterExpiredByDefault() {
        HttpHeaders headersA = jsonAuthHeaders(registerUser("Community User A"));
        HttpHeaders headersB = jsonAuthHeaders(registerUser("Community User B"));

        StoreResponse store1 = createStore(headersA, "Mercado Oferta 1", "55666777000188");
        StoreResponse store2 = createStore(headersA, "Mercado Oferta 2", "66777888000199");

        Instant now = Instant.now();

        // Store 1 - Pilão 500g R$ 22.00 antigo (10 dias -> MEDIUM) e depois R$ 19.50 hoje (HIGH)
        postManualPrice(headersA, new ManualPriceObservationRequest(
                store1.id(), PILAO_500G_VARIANT_ID, new BigDecimal("22.00"), false, now.minus(Duration.ofDays(10))
        ));
        PriceOfferResponse newestStore1 = postManualPrice(headersA, new ManualPriceObservationRequest(
                store1.id(), PILAO_500G_VARIANT_ID, new BigDecimal("19.50"), true, now.minus(Duration.ofHours(2))
        ));
        assertThat(newestStore1.normalizedUnitPrice()).isEqualByComparingTo("39.0000");
        assertThat(newestStore1.source()).isEqualTo(PriceSource.MANUAL);
        assertThat(newestStore1.freshness()).isEqualTo(PriceFreshness.HIGH);

        // Store 2 - Melitta 500g R$ 15.00 expirado (50 dias -> EXPIRED)
        postManualPrice(headersA, new ManualPriceObservationRequest(
                store2.id(), MELITTA_500G_VARIANT_ID, new BigDecimal("15.00"), false, now.minus(Duration.ofDays(50))
        ));

        // User B consulta ofertas vigentes -> só deve ver Store 1 (R$ 39,00/kg) sem nenhum campo userId/receiptId
        ResponseEntity<String> rawOffers = restTemplate.exchange(
                "/api/v1/pricing/products/" + COFFEE_ID + "/offers",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                String.class
        );
        assertThat(rawOffers.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rawOffers.getBody()).doesNotContain("userId").doesNotContain("receiptId");

        ResponseEntity<ProductOffersResponse> activeOffers = restTemplate.exchange(
                "/api/v1/pricing/products/" + COFFEE_ID + "/offers",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                ProductOffersResponse.class
        );
        assertThat(activeOffers.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activeOffers.getBody().lowestNormalizedPrice()).isEqualByComparingTo("39.0000");
        assertThat(activeOffers.getBody().offers())
                .filteredOn(o -> o.storeId().equals(store1.id()) || o.storeId().equals(store2.id()))
                .singleElement()
                .satisfies(o -> {
                    assertThat(o.storeId()).isEqualTo(store1.id());
                    assertThat(o.price()).isEqualByComparingTo("19.50");
                    assertThat(o.normalizedUnitPrice()).isEqualByComparingTo("39.0000");
                    assertThat(o.promo()).isTrue();
                    assertThat(o.freshness()).isEqualTo(PriceFreshness.HIGH);
                });

        // includeExpired=true inclui a oferta de 50 dias atrás ordenada primeiro pelo menor preço (R$ 30,00/kg)
        ResponseEntity<ProductOffersResponse> allOffers = restTemplate.exchange(
                "/api/v1/pricing/products/" + COFFEE_ID + "/offers?includeExpired=true",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                ProductOffersResponse.class
        );
        assertThat(allOffers.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(allOffers.getBody().offers())
                .filteredOn(o -> o.storeId().equals(store1.id()) || o.storeId().equals(store2.id()))
                .hasSize(2)
                .satisfiesExactly(
                        first -> {
                            assertThat(first.storeId()).isEqualTo(store2.id());
                            assertThat(first.freshness()).isEqualTo(PriceFreshness.EXPIRED);
                            assertThat(first.normalizedUnitPrice()).isEqualByComparingTo("30.0000");
                        },
                        second -> {
                            assertThat(second.storeId()).isEqualTo(store1.id());
                            assertThat(second.freshness()).isEqualTo(PriceFreshness.HIGH);
                            assertThat(second.normalizedUnitPrice()).isEqualByComparingTo("39.0000");
                        }
                );

        // Produto inexistente -> 404
        ResponseEntity<String> notFound = restTemplate.exchange(
                "/api/v1/pricing/products/" + UUID.randomUUID() + "/offers",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                String.class
        );
        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private PriceOfferResponse postManualPrice(HttpHeaders headers, ManualPriceObservationRequest request) {
        ResponseEntity<PriceOfferResponse> response = restTemplate.exchange(
                "/api/v1/pricing/observations/manual",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                PriceOfferResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    private StoreResponse createStore(HttpHeaders headers, String name, String cnpj) {
        CreateStoreRequest request = new CreateStoreRequest(
                name, "Rede Comunitária", cnpj, "Av. Teste, 100", "São Caetano do Sul", "SP",
                new BigDecimal("-23.622500"), new BigDecimal("-46.554800")
        );
        ResponseEntity<StoreResponse> response = restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                StoreResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    private String registerUser(String name) {
        String email = "pricing-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest(name, email, "SenhaForte123!"),
                AuthResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().accessToken();
    }

    private HttpHeaders jsonAuthHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
