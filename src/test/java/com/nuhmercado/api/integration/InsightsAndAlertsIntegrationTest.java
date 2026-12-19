package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.insights.dto.CreatePriceAlertRequest;
import com.nuhmercado.api.insights.dto.PriceAlertResponse;
import com.nuhmercado.api.insights.dto.ReplenishmentSuggestionResponse;
import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

class InsightsAndAlertsIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID CAMIL_5KG = UUID.fromString("33333333-3333-4333-8333-000000000001");
    private static final byte[] PNG_1X1 = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="
    );

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldSuggestReplenishmentTriggerAlertsAndIsolateUsers() {
        String tokenA = registerUser("Insights A");
        String tokenB = registerUser("Insights B");
        HttpHeaders headersA = jsonAuthHeaders(tokenA);
        HttpHeaders headersB = jsonAuthHeaders(tokenB);

        StoreResponse store = restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.POST,
                new HttpEntity<>(new CreateStoreRequest(
                        "Insights Store " + UUID.randomUUID().toString().substring(0, 6),
                        "InsightsChain",
                        "55111222000177",
                        "Av. Goiás, 900",
                        "São Caetano do Sul",
                        "SP",
                        new BigDecimal("-23.620000"),
                        new BigDecimal("-46.555000")
                ), headersA),
                StoreResponse.class
        ).getBody();

        Instant now = Instant.now();
        // Usuário A confirma 2 notinhas de Arroz Camil 5kg espaçadas em 15 dias
        confirmRiceReceipt(tokenA, headersA, store.id(), now.minus(Duration.ofDays(31)));
        confirmRiceReceipt(tokenA, headersA, store.id(), now.minus(Duration.ofDays(16)));

        // Sugestão de reposição visível apenas para A
        List<ReplenishmentSuggestionResponse> suggestionsA = restTemplate.exchange(
                "/api/v1/insights/replenishment",
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                new ParameterizedTypeReference<List<ReplenishmentSuggestionResponse>>() {}
        ).getBody();
        assertThat(suggestionsA)
                .anySatisfy(s -> {
                    assertThat(s.canonicalProductId()).isEqualTo(RICE_ID);
                    assertThat(s.averageIntervalDays()).isEqualTo(15);
                    assertThat(s.dueNow()).isTrue();
                });

        List<ReplenishmentSuggestionResponse> suggestionsB = restTemplate.exchange(
                "/api/v1/insights/replenishment",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                new ParameterizedTypeReference<List<ReplenishmentSuggestionResponse>>() {}
        ).getBody();
        assertThat(suggestionsB).isEmpty();

        // Alerta de preço de B disparado por oferta comunitária registrada por A
        PriceAlertResponse createdAlert = restTemplate.exchange(
                "/api/v1/price-alerts",
                HttpMethod.POST,
                new HttpEntity<>(new CreatePriceAlertRequest(RICE_ID, null, new BigDecimal("5.5000")), headersB),
                PriceAlertResponse.class
        ).getBody();
        assertThat(createdAlert).isNotNull();

        restTemplate.exchange(
                "/api/v1/pricing/observations/manual",
                HttpMethod.POST,
                new HttpEntity<>(new ManualPriceObservationRequest(store.id(), CAMIL_5KG, new BigDecimal("22.50"), true, now), headersA),
                String.class
        );

        List<PriceAlertResponse> triggeredB = restTemplate.exchange(
                "/api/v1/price-alerts?onlyTriggered=true",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                new ParameterizedTypeReference<List<PriceAlertResponse>>() {}
        ).getBody();
        assertThat(triggeredB).hasSize(1);
        assertThat(triggeredB.get(0).triggered()).isTrue();
        assertThat(triggeredB.get(0).currentBestNormalizedPrice()).isLessThanOrEqualTo(new BigDecimal("4.5000"));

        // Isolamento: A não consegue deletar alerta de B
        ResponseEntity<String> deleteByA = restTemplate.exchange(
                "/api/v1/price-alerts/" + createdAlert.id(),
                HttpMethod.DELETE,
                new HttpEntity<>(headersA),
                String.class
        );
        assertThat(deleteByA.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // B consegue deletar seu próprio alerta
        ResponseEntity<Void> deleteByB = restTemplate.exchange(
                "/api/v1/price-alerts/" + createdAlert.id(),
                HttpMethod.DELETE,
                new HttpEntity<>(headersB),
                Void.class
        );
        assertThat(deleteByB.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    private void confirmRiceReceipt(String token, HttpHeaders jsonHeaders, UUID storeId, Instant purchasedAt) {
        HttpHeaders multipartHeaders = new HttpHeaders();
        multipartHeaders.setBearerAuth(token);
        multipartHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        ByteArrayResource image = new ByteArrayResource(PNG_1X1) {
            @Override
            public String getFilename() {
                return "receipt.png";
            }
        };
        String accessKey = "352612" + String.format("%038d", Math.abs(UUID.randomUUID().getMostSignificantBits()) % 1_000_000_000_000L);
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("image", image);
        form.add("storeId", storeId.toString());
        form.add("accessKey", accessKey);

        ReceiptDetailResponse scanned = restTemplate.exchange(
                "/api/v1/receipts/scan", HttpMethod.POST, new HttpEntity<>(form, multipartHeaders), ReceiptDetailResponse.class
        ).getBody();

        ConfirmReceiptRequest confirmReq = new ConfirmReceiptRequest(
                storeId,
                purchasedAt,
                new BigDecimal("29.90"),
                null,
                false,
                List.of(new ConfirmReceiptItemRequest(
                        "001", "ARROZ CAMIL 5KG", BigDecimal.ONE, "UN", new BigDecimal("29.90"), BigDecimal.ZERO, new BigDecimal("29.90"), CAMIL_5KG
                ))
        );
        ResponseEntity<String> confirmRes = restTemplate.exchange(
                "/api/v1/receipts/" + scanned.id() + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmReq, jsonHeaders),
                String.class
        );
        assertThat(confirmRes.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private String registerUser(String name) {
        String email = "insights-" + UUID.randomUUID() + "@nuhmercado.local";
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
