package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.pricing.dto.OptimizeListResponse;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.store.dto.StoreReviewItemResponse;
import com.nuhmercado.api.store.dto.StoreReviewsOverviewResponse;
import com.nuhmercado.api.store.dto.UpsertStoreReviewRequest;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import com.nuhmercado.api.user.dto.UpdateUserProfileRequest;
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
import org.springframework.http.client.JdkClientHttpRequestFactory;

class StoreReviewIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID CAMIL_5KG = UUID.fromString("33333333-3333-4333-8333-000000000001");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldPersistReviewsAggregateRatingsAndFilterOptimizerByMinRating() {
        restTemplate.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());

        HttpHeaders headersA = jsonAuthHeaders(registerUser("Maria Souza"));
        HttpHeaders headersB = jsonAuthHeaders(registerUser("Carlos Pereira"));

        BigDecimal originLat = new BigDecimal("-22.300000");
        BigDecimal originLng = new BigDecimal("-45.300000");
        UpdateUserProfileRequest locReq = new UpdateUserProfileRequest(
                null, originLat, originLng, new BigDecimal("1.50"), BigDecimal.ZERO, new BigDecimal("5.00"), null
        );
        restTemplate.exchange("/api/v1/users/me", HttpMethod.PATCH, new HttpEntity<>(locReq, headersB), String.class);

        StoreResponse cheapLowRated = createStore(headersA, "Review Cheap Low", "44111222000111",
                new BigDecimal("-22.301000"), new BigDecimal("-45.300000"));
        StoreResponse betterHighRated = createStore(headersA, "Review Better High", "44222333000122",
                new BigDecimal("-22.302000"), new BigDecimal("-45.300000"));

        // Usuário A e B avaliam os mercados (A também atualiza sua nota sem duplicar)
        putReview(headersA, cheapLowRated.id(), new UpsertStoreReviewRequest(1, 1, 2, 2, "Sujeira e fila"));
        putReview(headersA, cheapLowRated.id(), new UpsertStoreReviewRequest(2, 2, 2, 2, "Melhorou um pouco"));
        putReview(headersB, betterHighRated.id(), new UpsertStoreReviewRequest(5, 5, 5, 4, "Excelente organização"));

        // Verifica overview e privacidade do nome
        ResponseEntity<StoreReviewsOverviewResponse> overviewRes = restTemplate.exchange(
                "/api/v1/stores/" + cheapLowRated.id() + "/reviews",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                StoreReviewsOverviewResponse.class
        );
        assertThat(overviewRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(overviewRes.getBody().summary().ratingsCount()).isEqualTo(1L);
        assertThat(overviewRes.getBody().summary().averageRating()).isEqualByComparingTo("2.00");
        assertThat(overviewRes.getBody().reviews().get(0).authorDisplayName()).isEqualTo("Maria S.");
        assertThat(overviewRes.getBody().reviews().get(0).mine()).isFalse();

        // Verifica GET /stores/{id} retornando média
        StoreResponse fetched = restTemplate.exchange(
                "/api/v1/stores/" + betterHighRated.id(),
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                StoreResponse.class
        ).getBody();
        assertThat(fetched.ratingsCount()).isEqualTo(1L);
        assertThat(fetched.averageRating()).isEqualByComparingTo("4.75");

        // Preços: cheapLowRated mais barato (R$ 20), betterHighRated mais caro (R$ 30)
        Instant now = Instant.now();
        postPrice(headersA, cheapLowRated.id(), "20.00", now);
        postPrice(headersA, betterHighRated.id(), "30.00", now);

        UUID listId = restTemplate.exchange(
                "/api/v1/shopping-lists",
                HttpMethod.POST,
                new HttpEntity<>(new CreateShoppingListRequest("Lista Nota Minima"), headersB),
                ShoppingListSummaryResponse.class
        ).getBody().id();
        restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(new AddShoppingListItemRequest(
                        RICE_ID, new BigDecimal("5"), "kg", PreferenceMode.CHEAPEST, List.of(), null
                ), headersB),
                String.class
        );

        // Sem minRating -> vence cheapLowRated
        OptimizeListResponse unfiltered = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/optimize?costPerKm=0",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                OptimizeListResponse.class
        ).getBody();
        assertThat(unfiltered.bestStore().storeId()).isEqualTo(cheapLowRated.id());
        assertThat(unfiltered.bestStore().averageRating()).isEqualByComparingTo("2.00");

        // Com minRating=4.0 -> filtra cheapLowRated e vence betterHighRated!
        OptimizeListResponse filtered = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/optimize?costPerKm=0&minRating=4.0",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                OptimizeListResponse.class
        ).getBody();
        assertThat(filtered.minRating()).isEqualByComparingTo("4.0");
        assertThat(filtered.bestStore().storeId()).isEqualTo(betterHighRated.id());
        assertThat(filtered.bestStore().averageRating()).isEqualByComparingTo("4.75");
        assertThat(filtered.eligibleStores()).hasSize(1);

        // Deletar avaliação de A
        ResponseEntity<Void> delRes = restTemplate.exchange(
                "/api/v1/stores/" + cheapLowRated.id() + "/reviews/me",
                HttpMethod.DELETE,
                new HttpEntity<>(headersA),
                Void.class
        );
        assertThat(delRes.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    private void putReview(HttpHeaders headers, UUID storeId, UpsertStoreReviewRequest req) {
        ResponseEntity<StoreReviewItemResponse> res = restTemplate.exchange(
                "/api/v1/stores/" + storeId + "/reviews/me",
                HttpMethod.PUT,
                new HttpEntity<>(req, headers),
                StoreReviewItemResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private StoreResponse createStore(HttpHeaders headers, String name, String cnpj, BigDecimal lat, BigDecimal lng) {
        return restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.POST,
                new HttpEntity<>(new CreateStoreRequest(name, "ReviewChain", cnpj, "Rua Rev, 1", "São Caetano do Sul", "SP", lat, lng), headers),
                StoreResponse.class
        ).getBody();
    }

    private void postPrice(HttpHeaders headers, UUID storeId, String price, Instant now) {
        restTemplate.exchange(
                "/api/v1/pricing/observations/manual",
                HttpMethod.POST,
                new HttpEntity<>(new ManualPriceObservationRequest(storeId, CAMIL_5KG, new BigDecimal(price), false, now), headers),
                String.class
        );
    }

    private String registerUser(String name) {
        String email = "rev-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest(name, email, "SenhaForte123!"),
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
