package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.flyer.domain.FlyerImportStatus;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerItemRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerResponse;
import com.nuhmercado.api.flyer.dto.FlyerDetailResponse;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.dto.ProductOffersResponse;
import com.nuhmercado.api.receipt.dto.MonthlySpendingSummaryResponse;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

class FlyerImportIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID CAMIL_5KG = UUID.fromString("33333333-3333-4333-8333-000000000001");
    private static final byte[] PNG_1X1 = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="
    );

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldScanAndConfirmFlyerWithoutAffectingPersonalSpendingSummary() {
        String token = registerUser();
        HttpHeaders jsonHeaders = jsonAuthHeaders(token);

        CreateStoreRequest storeReq = new CreateStoreRequest(
                "Flyer Store " + UUID.randomUUID().toString().substring(0, 6),
                "Coop",
                "77111222000199",
                "Av. Goiás, 500",
                "São Caetano do Sul",
                "SP",
                new BigDecimal("-23.620000"),
                new BigDecimal("-46.555000")
        );
        StoreResponse store = restTemplate.exchange(
                "/api/v1/stores", HttpMethod.POST, new HttpEntity<>(storeReq, jsonHeaders), StoreResponse.class
        ).getBody();

        // 1) Upload da imagem do encarte
        HttpHeaders multipartHeaders = new HttpHeaders();
        multipartHeaders.setBearerAuth(token);
        multipartHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        ByteArrayResource imageResource = new ByteArrayResource(PNG_1X1) {
            @Override
            public String getFilename() {
                return "encarte.png";
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", imageResource);
        body.add("storeId", store.id().toString());
        body.add("validUntil", LocalDate.now().plusDays(7).toString());

        ResponseEntity<FlyerDetailResponse> scanRes = restTemplate.exchange(
                "/api/v1/flyers/scan",
                HttpMethod.POST,
                new HttpEntity<>(body, multipartHeaders),
                FlyerDetailResponse.class
        );
        assertThat(scanRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(scanRes.getBody().status()).isEqualTo(FlyerImportStatus.PENDING_REVIEW);
        assertThat(scanRes.getBody().items()).hasSize(3);

        // 2) Confirmação em lote
        ConfirmFlyerRequest confirmReq = new ConfirmFlyerRequest(
                store.id(),
                LocalDate.now().plusDays(7),
                List.of(new ConfirmFlyerItemRequest("Arroz Camil 5kg", new BigDecimal("21.50"), CAMIL_5KG))
        );
        ResponseEntity<ConfirmFlyerResponse> confirmRes = restTemplate.exchange(
                "/api/v1/flyers/" + scanRes.getBody().id() + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmReq, jsonHeaders),
                ConfirmFlyerResponse.class
        );
        assertThat(confirmRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(confirmRes.getBody().flyer().status()).isEqualTo(FlyerImportStatus.CONFIRMED);
        assertThat(confirmRes.getBody().priceObservationsCreated()).isEqualTo(1);

        // 3) Re-confirmação bloqueada (409 Conflict)
        ResponseEntity<String> conflictRes = restTemplate.exchange(
                "/api/v1/flyers/" + scanRes.getBody().id() + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmReq, jsonHeaders),
                String.class
        );
        assertThat(conflictRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // 4) Oferta disponível na base comunitária com FLYER_OCR e promo=true
        ResponseEntity<ProductOffersResponse> offersRes = restTemplate.exchange(
                "/api/v1/pricing/products/" + RICE_ID + "/offers",
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                ProductOffersResponse.class
        );
        assertThat(offersRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(offersRes.getBody().offers())
                .anySatisfy(o -> {
                    assertThat(o.storeId()).isEqualTo(store.id());
                    assertThat(o.source()).isEqualTo(PriceSource.FLYER_OCR);
                    assertThat(o.promo()).isTrue();
                    assertThat(o.price()).isEqualByComparingTo("21.50");
                });

        // 5) Resumo pessoal de gastos continua zerado (encarte não é compra do usuário)
        LocalDate today = LocalDate.now();
        ResponseEntity<MonthlySpendingSummaryResponse> summaryRes = restTemplate.exchange(
                "/api/v1/receipts/summary/monthly?year=" + today.getYear() + "&month=" + today.getMonthValue(),
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                MonthlySpendingSummaryResponse.class
        );
        assertThat(summaryRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryRes.getBody().receiptCount()).isZero();
    }

    private String registerUser() {
        String email = "flyer-" + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest("Flyer Tester", email, "SenhaForte123!"),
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
