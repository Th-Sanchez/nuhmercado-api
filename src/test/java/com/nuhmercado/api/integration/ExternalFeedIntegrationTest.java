package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportRequest;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportResponse;
import com.nuhmercado.api.pricing.dto.ExternalFeedOfferItemRequest;
import com.nuhmercado.api.pricing.dto.ProductOffersResponse;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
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

class ExternalFeedIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID CAMIL_5KG = UUID.fromString("33333333-3333-4333-8333-000000000001");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldImportExternalFeedOffersWithExternalApiSource() {
        HttpHeaders headers = jsonAuthHeaders(registerUser());
        CreateStoreRequest storeReq = new CreateStoreRequest(
                "API Feed Store " + UUID.randomUUID().toString().substring(0, 6),
                "FeedChain",
                "66111222000188",
                "Av. Kennedy, 200",
                "São Caetano do Sul",
                "SP",
                new BigDecimal("-23.621000"),
                new BigDecimal("-46.556000")
        );
        StoreResponse store = restTemplate.exchange(
                "/api/v1/stores", HttpMethod.POST, new HttpEntity<>(storeReq, headers), StoreResponse.class
        ).getBody();

        ExternalFeedImportRequest req = new ExternalFeedImportRequest(
                "FEED_TESTE_SCS",
                store.id(),
                List.of(
                        new ExternalFeedOfferItemRequest(CAMIL_5KG, null, new BigDecimal("22.40"), true, Instant.now()),
                        new ExternalFeedOfferItemRequest(null, "7890009999999", new BigDecimal("5.00"), false, Instant.now())
                )
        );

        ResponseEntity<ExternalFeedImportResponse> importRes = restTemplate.exchange(
                "/api/v1/pricing/feeds/import",
                HttpMethod.POST,
                new HttpEntity<>(req, headers),
                ExternalFeedImportResponse.class
        );
        assertThat(importRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(importRes.getBody().importedCount()).isEqualTo(1);
        assertThat(importRes.getBody().skippedCount()).isEqualTo(1);
        assertThat(importRes.getBody().offers().get(0).source()).isEqualTo(PriceSource.EXTERNAL_API);

        ResponseEntity<ProductOffersResponse> offersRes = restTemplate.exchange(
                "/api/v1/pricing/products/" + RICE_ID + "/offers",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                ProductOffersResponse.class
        );
        assertThat(offersRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(offersRes.getBody().offers())
                .anySatisfy(o -> {
                    assertThat(o.storeId()).isEqualTo(store.id());
                    assertThat(o.source()).isEqualTo(PriceSource.EXTERNAL_API);
                    assertThat(o.price()).isEqualByComparingTo("22.40");
                });
    }

    private String registerUser() {
        String email = "feed-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest("Feed Tester", email, "SenhaForte123!"),
                AuthResponse.class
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
