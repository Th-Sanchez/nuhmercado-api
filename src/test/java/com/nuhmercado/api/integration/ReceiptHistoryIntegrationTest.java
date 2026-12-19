package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.MonthlySpendingSummaryResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceHistoryDetailResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceVariationResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.ReceiptHistoryPageResponse;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.store.dto.CreateStoreRequest;
import com.nuhmercado.api.store.dto.StoreResponse;
import com.nuhmercado.api.support.AbstractPostgresIntegrationTest;
import com.nuhmercado.api.user.dto.AuthResponse;
import com.nuhmercado.api.user.dto.RegisterRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

class ReceiptHistoryIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID COFFEE_ID = UUID.fromString("22222222-2222-4222-8222-000000000003");
    private static final UUID PILAO_500G_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000006");
    private static final UUID TIO_JOAO_5KG_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000002");

    @Autowired
    private TestRestTemplate restTemplate;

    @MockitoBean
    private ReceiptVisionExtractor receiptVisionExtractor;

    @BeforeEach
    void resetMock() {
        reset(receiptVisionExtractor);
    }

    @Test
    void shouldReturnIsolatedHistoryMonthlySummaryAndPriceVariations() {
        String tokenA = registerUser("History User A");
        String tokenB = registerUser("History User B");
        HttpHeaders headersA = jsonAuthHeaders(tokenA);
        HttpHeaders headersB = jsonAuthHeaders(tokenB);

        StoreResponse store1 = createStore(headersA, "Mercado Alpha", "33444555000166");
        StoreResponse store2 = createStore(headersA, "Mercado Beta", "44555666000177");

        // User A - Compra 1 (05/12/2026) no Mercado Alpha: Café 500g R$ 20,00 + Arroz 5kg R$ 30,00 = R$ 50,00
        UUID receiptA1 = scanAndConfirm(
                tokenA,
                headersA,
                "35261233444555000166650010000001011000000101",
                store1,
                Instant.parse("2026-12-05T15:00:00Z"),
                new BigDecimal("50.00"),
                List.of(
                        new ConfirmReceiptItemRequest("A01", "CAFE PILAO 500G", BigDecimal.ONE, "UN",
                                new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("20.00"), PILAO_500G_VARIANT_ID),
                        new ConfirmReceiptItemRequest("A02", "ARROZ TIO JOAO 5KG", BigDecimal.ONE, "UN",
                                new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"), TIO_JOAO_5KG_VARIANT_ID)
                )
        );

        // User A - Compra 2 (15/12/2026) no Mercado Beta: Café 500g R$ 25,00 (+25.00%)
        UUID receiptA2 = scanAndConfirm(
                tokenA,
                headersA,
                "35261244555666000177650010000001021000000102",
                store2,
                Instant.parse("2026-12-15T15:00:00Z"),
                new BigDecimal("25.00"),
                List.of(
                        new ConfirmReceiptItemRequest("B01", "CAFE PILAO 500G", BigDecimal.ONE, "UN",
                                new BigDecimal("25.00"), BigDecimal.ZERO, new BigDecimal("25.00"), PILAO_500G_VARIANT_ID)
                )
        );

        // User A - Notinha pendente (não confirmada) não deve entrar em histórico/resumo/variações
        scanOnly(
                tokenA,
                "35261233444555000166650010000001031000000103",
                store1,
                Instant.parse("2026-12-16T15:00:00Z"),
                new BigDecimal("99.00")
        );

        // User B - Compra confirmada no mesmo mês e mercado (deve ficar isolada)
        UUID receiptB1 = scanAndConfirm(
                tokenB,
                headersB,
                "35261233444555000166650010000002011000000201",
                store1,
                Instant.parse("2026-12-10T15:00:00Z"),
                new BigDecimal("100.00"),
                List.of(
                        new ConfirmReceiptItemRequest("X01", "CAFE PILAO 500G", new BigDecimal("2"), "UN",
                                new BigDecimal("50.00"), BigDecimal.ZERO, new BigDecimal("100.00"), PILAO_500G_VARIANT_ID)
                )
        );

        // 1) Histórico paginado de A (size=1)
        ResponseEntity<ReceiptHistoryPageResponse> pageA = restTemplate.exchange(
                "/api/v1/receipts?year=2026&month=12&page=0&size=1",
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                ReceiptHistoryPageResponse.class
        );
        assertThat(pageA.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(pageA.getBody().totalElements()).isEqualTo(2);
        assertThat(pageA.getBody().totalPages()).isEqualTo(2);
        assertThat(pageA.getBody().content()).hasSize(1);
        assertThat(pageA.getBody().content().get(0).id()).isEqualTo(receiptA2);
        assertThat(pageA.getBody().content().get(0).storeName()).isEqualTo("Mercado Beta");
        assertThat(pageA.getBody().content().get(0).itemsCount()).isEqualTo(1);

        // 2) Filtro por mercado para A
        ResponseEntity<ReceiptHistoryPageResponse> filteredByStore = restTemplate.exchange(
                "/api/v1/receipts?year=2026&month=12&storeId=" + store1.id(),
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                ReceiptHistoryPageResponse.class
        );
        assertThat(filteredByStore.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(filteredByStore.getBody().totalElements()).isEqualTo(1);
        assertThat(filteredByStore.getBody().content().get(0).id()).isEqualTo(receiptA1);
        assertThat(filteredByStore.getBody().content().get(0).itemsCount()).isEqualTo(2);

        // 3) Resumo mensal de A (R$ 75,00 total, 2 compras, ticket médio R$ 37,50)
        ResponseEntity<MonthlySpendingSummaryResponse> summaryA = restTemplate.exchange(
                "/api/v1/receipts/summary/monthly?year=2026&month=12",
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                MonthlySpendingSummaryResponse.class
        );
        assertThat(summaryA.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryA.getBody().totalSpent()).isEqualByComparingTo("75.00");
        assertThat(summaryA.getBody().receiptCount()).isEqualTo(2);
        assertThat(summaryA.getBody().averageTicket()).isEqualByComparingTo("37.50");
        assertThat(summaryA.getBody().byStore()).hasSize(2);
        assertThat(summaryA.getBody().byStore().get(0).storeId()).isEqualTo(store1.id());
        assertThat(summaryA.getBody().byStore().get(0).totalSpent()).isEqualByComparingTo("50.00");
        assertThat(summaryA.getBody().byStore().get(0).percentageOfTotal()).isEqualByComparingTo("66.67");
        assertThat(summaryA.getBody().byStore().get(1).storeId()).isEqualTo(store2.id());
        assertThat(summaryA.getBody().byStore().get(1).totalSpent()).isEqualByComparingTo("25.00");
        assertThat(summaryA.getBody().byStore().get(1).percentageOfTotal()).isEqualByComparingTo("33.33");

        // 4) Isolamento de B
        ResponseEntity<MonthlySpendingSummaryResponse> summaryB = restTemplate.exchange(
                "/api/v1/receipts/summary/monthly?year=2026&month=12",
                HttpMethod.GET,
                new HttpEntity<>(headersB),
                MonthlySpendingSummaryResponse.class
        );
        assertThat(summaryB.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryB.getBody().totalSpent()).isEqualByComparingTo("100.00");
        assertThat(summaryB.getBody().receiptCount()).isEqualTo(1);
        assertThat(summaryB.getBody().byStore()).hasSize(1);

        ResponseEntity<String> crossUserDetail = restTemplate.exchange(
                "/api/v1/receipts/" + receiptB1,
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                String.class
        );
        assertThat(crossUserDetail.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // 5) Variações de preço de A (Café subiu +25.00%: R$ 40/kg -> R$ 50/kg; Arroz com 1 compra)
        ResponseEntity<List<ProductPriceVariationResponse>> variationsA = restTemplate.exchange(
                "/api/v1/receipts/price-variations?limit=20",
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(variationsA.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(variationsA.getBody()).hasSize(2);
        assertThat(variationsA.getBody())
                .filteredOn(v -> v.canonicalProductId().equals(COFFEE_ID))
                .singleElement()
                .satisfies(v -> {
                    assertThat(v.latestNormalizedPrice()).isEqualByComparingTo("50.0000");
                    assertThat(v.previousNormalizedPrice()).isEqualByComparingTo("40.0000");
                    assertThat(v.variationPercent()).isEqualByComparingTo("25.00");
                    assertThat(v.latestStoreName()).isEqualTo("Mercado Beta");
                    assertThat(v.observationCount()).isEqualTo(2);
                });
        assertThat(variationsA.getBody())
                .filteredOn(v -> !v.canonicalProductId().equals(COFFEE_ID))
                .singleElement()
                .satisfies(v -> {
                    assertThat(v.variationPercent()).isNull();
                    assertThat(v.observationCount()).isEqualTo(1);
                });

        // 6) Detalhe cronológico de preço do Café para A
        ResponseEntity<ProductPriceHistoryDetailResponse> coffeeDetail = restTemplate.exchange(
                "/api/v1/receipts/price-variations/" + COFFEE_ID,
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                ProductPriceHistoryDetailResponse.class
        );
        assertThat(coffeeDetail.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(coffeeDetail.getBody().variationPercent()).isEqualByComparingTo("25.00");
        assertThat(coffeeDetail.getBody().points()).hasSize(2);
        assertThat(coffeeDetail.getBody().points().get(0).storeName()).isEqualTo("Mercado Alpha");
        assertThat(coffeeDetail.getBody().points().get(0).packagePrice()).isEqualByComparingTo("20.00");
        assertThat(coffeeDetail.getBody().points().get(1).storeName()).isEqualTo("Mercado Beta");
        assertThat(coffeeDetail.getBody().points().get(1).packagePrice()).isEqualByComparingTo("25.00");

        // 7) Filtro parcial de período inválido -> 400
        ResponseEntity<String> invalidPeriod = restTemplate.exchange(
                "/api/v1/receipts?year=2026",
                HttpMethod.GET,
                new HttpEntity<>(headersA),
                String.class
        );
        assertThat(invalidPeriod.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private UUID scanAndConfirm(
            String token,
            HttpHeaders jsonHeaders,
            String accessKey,
            StoreResponse store,
            Instant purchasedAt,
            BigDecimal totalAmount,
            List<ConfirmReceiptItemRequest> items
    ) {
        UUID receiptId = scanOnly(token, accessKey, store, purchasedAt, totalAmount);
        ConfirmReceiptRequest confirmReq = new ConfirmReceiptRequest(
                store.id(),
                purchasedAt,
                totalAmount,
                null,
                false,
                items
        );
        ResponseEntity<ConfirmReceiptResponse> confirmed = restTemplate.exchange(
                "/api/v1/receipts/" + receiptId + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmReq, jsonHeaders),
                ConfirmReceiptResponse.class
        );
        assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.OK);
        return receiptId;
    }

    private UUID scanOnly(String token, String accessKey, StoreResponse store, Instant purchasedAt, BigDecimal totalAmount) {
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                store.name(),
                store.cnpj(),
                purchasedAt,
                totalAmount,
                List.of(new ExtractedReceiptItem("TMP", "ITEM TEMP", BigDecimal.ONE, "UN", totalAmount, BigDecimal.ZERO, totalAmount)),
                Map.of("provider", "mock-history-it")
        ));

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ByteArrayResource imageResource = new ByteArrayResource(new byte[]{1, 2, 3, 4}) {
            @Override
            public String getFilename() {
                return "receipt.jpg";
            }
        };
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.IMAGE_JPEG);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", new HttpEntity<>(imageResource, partHeaders));
        body.add("accessKey", accessKey);
        body.add("storeId", store.id().toString());

        ResponseEntity<ReceiptDetailResponse> scan = restTemplate.exchange(
                "/api/v1/receipts/scan",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                ReceiptDetailResponse.class
        );
        assertThat(scan.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return scan.getBody().id();
    }

    private StoreResponse createStore(HttpHeaders headers, String name, String cnpj) {
        CreateStoreRequest request = new CreateStoreRequest(
                name, "Rede Teste", cnpj, "Rua Teste, 100", "São Caetano do Sul", "SP",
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
        String email = "history-" + UUID.randomUUID() + "@nuhmercado.local";
        RegisterRequest req = new RegisterRequest(name, email, "SenhaForte123!");
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/register", req, AuthResponse.class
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
