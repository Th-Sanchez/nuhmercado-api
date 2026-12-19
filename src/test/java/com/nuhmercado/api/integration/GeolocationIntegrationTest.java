package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import com.nuhmercado.api.user.dto.UpdateUserProfileRequest;
import com.nuhmercado.api.user.dto.UserProfileResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;

class GeolocationIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldSaveDefaultLocationRejectPartialCoordinatesAndSortNearbyStores() {
        restTemplate.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());

        String email = "geo-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> register = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest("Geo User", email, "SenhaForte123!"),
                AuthResponse.class
        );
        assertThat(register.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(register.getBody().accessToken());
        headers.setContentType(MediaType.APPLICATION_JSON);

        // Coordenada parcial (apenas latitude) deve falhar com 400
        UpdateUserProfileRequest partial = new UpdateUserProfileRequest(
                null, new BigDecimal("-23.622900"), null, null, null, null, null
        );
        ResponseEntity<String> partialRes = restTemplate.exchange(
                "/api/v1/users/me", HttpMethod.PATCH, new HttpEntity<>(partial, headers), String.class
        );
        assertThat(partialRes.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        // Salva localização válida no Centro de São Caetano do Sul
        UpdateUserProfileRequest valid = new UpdateUserProfileRequest(
                null, new BigDecimal("-23.622900"), new BigDecimal("-46.554800"), null, null, null, null
        );
        ResponseEntity<UserProfileResponse> updated = restTemplate.exchange(
                "/api/v1/users/me", HttpMethod.PATCH, new HttpEntity<>(valid, headers), UserProfileResponse.class
        );
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updated.getBody().defaultLatitude()).isEqualByComparingTo("-23.622900");
        assertThat(updated.getBody().defaultLongitude()).isEqualByComparingTo("-46.554800");

        // Consulta mercados próximos dentro de 3 km ordenados por distância
        ResponseEntity<List<StoreResponse>> nearby = restTemplate.exchange(
                "/api/v1/stores?lat=-23.622900&lng=-46.554800&radiusKm=3",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(nearby.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(nearby.getBody()).isNotEmpty();
        assertThat(nearby.getBody()).allSatisfy(store -> {
            assertThat(store.distanceKm()).isNotNull().isLessThanOrEqualTo(new BigDecimal("3.00"));
            assertThat(store.estimatedTravelMinutes()).isNotNull().isGreaterThanOrEqualTo(1);
        });
        for (int i = 1; i < nearby.getBody().size(); i++) {
            assertThat(nearby.getBody().get(i).distanceKm())
                    .isGreaterThanOrEqualTo(nearby.getBody().get(i - 1).distanceKm());
        }

        // Busca por proximidade com apenas lat deve falhar com 400
        ResponseEntity<String> partialStoreSearch = restTemplate.exchange(
                "/api/v1/stores?lat=-23.622900",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        assertThat(partialStoreSearch.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
