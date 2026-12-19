package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.catalog.dto.CreateCatalogVariantRequest;
import com.nuhmercado.api.catalog.dto.EanLookupResponse;
import com.nuhmercado.api.catalog.dto.ProductVariantResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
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

class CatalogEanIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldCreateVariantWithEanLookupLocallyRejectDuplicateAndHandleMiss() {
        HttpHeaders headers = jsonAuthHeaders(registerUser());
        String uniqueEan = "7899999" + String.format("%06d", Math.abs(UUID.randomUUID().hashCode() % 1_000_000));

        // 1) Miss antes de cadastrar (Open Food Facts desabilitado no perfil test)
        ResponseEntity<EanLookupResponse> missRes = restTemplate.exchange(
                "/api/v1/catalog/variants/by-ean/" + uniqueEan,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                EanLookupResponse.class
        );
        assertThat(missRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(missRes.getBody().foundLocally()).isFalse();
        assertThat(missRes.getBody().variant()).isNull();

        // 2) Cadastro via POST /api/v1/catalog/variants
        CreateCatalogVariantRequest createReq = new CreateCatalogVariantRequest(
                RICE_ID,
                "Marca Teste EAN",
                "Arroz Teste EAN 1kg",
                BigDecimal.ONE,
                "kg",
                uniqueEan
        );
        ResponseEntity<ProductVariantResponse> createdRes = restTemplate.exchange(
                "/api/v1/catalog/variants",
                HttpMethod.POST,
                new HttpEntity<>(createReq, headers),
                ProductVariantResponse.class
        );
        assertThat(createdRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createdRes.getBody().ean()).isEqualTo(uniqueEan);

        // 3) Hit local
        ResponseEntity<EanLookupResponse> hitRes = restTemplate.exchange(
                "/api/v1/catalog/variants/by-ean/" + uniqueEan,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                EanLookupResponse.class
        );
        assertThat(hitRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(hitRes.getBody().foundLocally()).isTrue();
        assertThat(hitRes.getBody().variant().id()).isEqualTo(createdRes.getBody().id());
        assertThat(hitRes.getBody().canonicalProductName()).isNotBlank();

        // 4) EAN duplicado -> 409 Conflict
        ResponseEntity<String> dupRes = restTemplate.exchange(
                "/api/v1/catalog/variants",
                HttpMethod.POST,
                new HttpEntity<>(createReq, headers),
                String.class
        );
        assertThat(dupRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // 5) EAN inválido -> 400 Bad Request
        ResponseEntity<String> invalidRes = restTemplate.exchange(
                "/api/v1/catalog/variants/by-ean/123",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class
        );
        assertThat(invalidRes.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private String registerUser() {
        String email = "ean-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest("EAN Tester", email, "SenhaForte123!"),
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
