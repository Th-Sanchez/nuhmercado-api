package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.dto.CanonicalProductResponse;
import com.nuhmercado.api.catalog.dto.ProductVariantResponse;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.MonthlySpendingSummaryResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceVariationResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.ReceiptHistoryPageResponse;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListDetailResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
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

class MvpEndToEndJourneyIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @MockitoBean
    private ReceiptVisionExtractor receiptVisionExtractor;

    @BeforeEach
    void resetMock() {
        reset(receiptVisionExtractor);
    }

    @Test
    void shouldCompleteFamilyMvpJourneyAcrossTwoSaoCaetanoStores() {
        // 1) Família cria conta
        String email = "familia.e2e." + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> registerRes = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest("Família Sanchez", email, "SenhaForte123!"),
                AuthResponse.class
        );
        assertThat(registerRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String token = registerRes.getBody().accessToken();
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setBearerAuth(token);
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);

        // 2) Consulta mercados pré-cadastrados em São Caetano do Sul
        ResponseEntity<List<StoreResponse>> storesRes = restTemplate.exchange(
                "/api/v1/stores?city=São Caetano do Sul",
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(storesRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(storesRes.getBody()).hasSizeGreaterThanOrEqualTo(2);
        StoreResponse store1 = storesRes.getBody().get(0);
        StoreResponse store2 = storesRes.getBody().get(1);

        // 3) Busca produtos no catálogo real (seed Flyway)
        ProductVariantResponse coffeeVariant = findVariant(jsonHeaders, "Pilão");
        ProductVariantResponse riceVariant = findVariant(jsonHeaders, "Tio João");
        CanonicalProductResponse milkCanonical = findCanonical(jsonHeaders, "Leite");
        ProductVariantResponse milkVariant = findVariantByCanonical(jsonHeaders, milkCanonical.id());

        // 4) Monta lista mista: SPECIFIC_VARIANT (café), SPECIFIC_BRANDS (arroz), CHEAPEST (leite)
        ResponseEntity<ShoppingListSummaryResponse> listRes = restTemplate.exchange(
                "/api/v1/shopping-lists",
                HttpMethod.POST,
                new HttpEntity<>(new CreateShoppingListRequest("Compras da Semana"), jsonHeaders),
                ShoppingListSummaryResponse.class
        );
        assertThat(listRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID listId = listRes.getBody().id();

        addItem(jsonHeaders, listId, new AddShoppingListItemRequest(
                coffeeVariant.canonicalProductId(), new BigDecimal("500"), "g",
                PreferenceMode.SPECIFIC_VARIANT, null, coffeeVariant.id()
        ));
        addItem(jsonHeaders, listId, new AddShoppingListItemRequest(
                riceVariant.canonicalProductId(), new BigDecimal("5"), "kg",
                PreferenceMode.SPECIFIC_BRANDS, List.of("Camil", "Tio João"), null
        ));
        addItem(jsonHeaders, listId, new AddShoppingListItemRequest(
                milkCanonical.id(), new BigDecimal("1"), "L",
                PreferenceMode.CHEAPEST, null, null
        ));

        // 5) Compra real 1 no mercado 1: café 500g R$ 20,00 + arroz 5kg R$ 30,00 = R$ 50,00
        Instant purchase1At = Instant.parse("2026-12-03T14:00:00Z");
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                store1.name(),
                store1.cnpj(),
                purchase1At,
                new BigDecimal("50.00"),
                List.of(
                        new ExtractedReceiptItem("E2E-001", "CAFE PILAO 500G", BigDecimal.ONE, "UN",
                                new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("20.00")),
                        new ExtractedReceiptItem("E2E-002", "ARROZ TIO JOAO 5KG", BigDecimal.ONE, "UN",
                                new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"))
                ),
                Map.of("provider", "e2e-mock")
        ));

        ReceiptDetailResponse scan1 = postScan(token, "35261211111111000100650010000000111000000011", store1.id());
        assertThat(scan1.items()).allMatch(i -> !i.matchedByAlias());

        ConfirmReceiptResponse confirm1 = confirmReceipt(jsonHeaders, scan1.id(), new ConfirmReceiptRequest(
                store1.id(),
                purchase1At,
                new BigDecimal("50.00"),
                listId,
                true,
                List.of(
                        new ConfirmReceiptItemRequest("E2E-001", "CAFE PILAO 500G", BigDecimal.ONE, "UN",
                                new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("20.00"), coffeeVariant.id()),
                        new ConfirmReceiptItemRequest("E2E-002", "ARROZ TIO JOAO 5KG", BigDecimal.ONE, "UN",
                                new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"), riceVariant.id())
                )
        ));
        assertThat(confirm1.autoCheckedItems()).hasSize(2);
        assertThat(confirm1.aliasesLearned()).isEqualTo(2);

        // 6) Re-scan no mesmo mercado reaproveita alias (apenas validação de memória, sem confirmar duplicata)
        ReceiptDetailResponse aliasCheckScan = postScan(token, "35261211111111000100650010000000121000000012", store1.id());
        assertThat(aliasCheckScan.items())
                .filteredOn(i -> "E2E-001".equals(i.rawCode()))
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.matchedByAlias()).isTrue();
                    assertThat(i.productVariantId()).isEqualTo(coffeeVariant.id());
                });

        // 7) Compra real 2 no mercado 2: café 500g R$ 24,00 (+20%) + leite 1L R$ 6,00 = R$ 30,00
        Instant purchase2At = Instant.parse("2026-12-14T18:30:00Z");
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                store2.name(),
                store2.cnpj(),
                purchase2At,
                new BigDecimal("30.00"),
                List.of(
                        new ExtractedReceiptItem("M2-01", "CAFE PILAO TRAD 500G", BigDecimal.ONE, "UN",
                                new BigDecimal("24.00"), BigDecimal.ZERO, new BigDecimal("24.00")),
                        new ExtractedReceiptItem("M2-02", "LEITE INTEGRAL 1L", BigDecimal.ONE, "UN",
                                new BigDecimal("6.00"), BigDecimal.ZERO, new BigDecimal("6.00"))
                ),
                Map.of("provider", "e2e-mock")
        ));

        ReceiptDetailResponse scan2 = postScan(token, "35261222222222000100650010000000211000000021", store2.id());
        ConfirmReceiptResponse confirm2 = confirmReceipt(jsonHeaders, scan2.id(), new ConfirmReceiptRequest(
                store2.id(),
                purchase2At,
                new BigDecimal("30.00"),
                listId,
                true,
                List.of(
                        new ConfirmReceiptItemRequest("M2-01", "CAFE PILAO TRAD 500G", BigDecimal.ONE, "UN",
                                new BigDecimal("24.00"), BigDecimal.ZERO, new BigDecimal("24.00"), coffeeVariant.id()),
                        new ConfirmReceiptItemRequest("M2-02", "LEITE INTEGRAL 1L", BigDecimal.ONE, "UN",
                                new BigDecimal("6.00"), BigDecimal.ZERO, new BigDecimal("6.00"), milkVariant.id())
                )
        ));
        assertThat(confirm2.autoCheckedItems()).hasSize(1);

        // 8) Todos os 3 itens da lista estão baixados automaticamente
        ResponseEntity<ShoppingListDetailResponse> listDetail = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId,
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                ShoppingListDetailResponse.class
        );
        assertThat(listDetail.getBody().items())
                .hasSize(3)
                .allMatch(item -> item.status() == ShoppingListItemStatus.BOUGHT);

        // 9) Histórico mensal consolidado (R$ 80,00 em 2 compras: 62.50% mercado 1, 37.50% mercado 2)
        ResponseEntity<MonthlySpendingSummaryResponse> summary = restTemplate.exchange(
                "/api/v1/receipts/summary/monthly?year=2026&month=12",
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                MonthlySpendingSummaryResponse.class
        );
        assertThat(summary.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summary.getBody().totalSpent()).isEqualByComparingTo("80.00");
        assertThat(summary.getBody().receiptCount()).isEqualTo(2);
        assertThat(summary.getBody().averageTicket()).isEqualByComparingTo("40.00");
        assertThat(summary.getBody().byStore()).hasSize(2);
        assertThat(summary.getBody().byStore().get(0).percentageOfTotal()).isEqualByComparingTo("62.50");
        assertThat(summary.getBody().byStore().get(1).percentageOfTotal()).isEqualByComparingTo("37.50");

        // 10) Lista de notinhas confirmadas no mês não inclui o scan pendente de alias
        ResponseEntity<ReceiptHistoryPageResponse> historyPage = restTemplate.exchange(
                "/api/v1/receipts?year=2026&month=12",
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                ReceiptHistoryPageResponse.class
        );
        assertThat(historyPage.getBody().totalElements()).isEqualTo(2);

        // 11) Variação de preço do café: +20.00%
        ResponseEntity<List<ProductPriceVariationResponse>> variations = restTemplate.exchange(
                "/api/v1/receipts/price-variations?limit=20",
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(variations.getBody())
                .filteredOn(v -> v.canonicalProductId().equals(coffeeVariant.canonicalProductId()))
                .singleElement()
                .satisfies(v -> {
                    assertThat(v.variationPercent()).isEqualByComparingTo("20.00");
                    assertThat(v.observationCount()).isEqualTo(2);
                    assertThat(v.latestStoreName()).isEqualTo(store2.name());
                });
    }

    private ProductVariantResponse findVariant(HttpHeaders headers, String query) {
        ResponseEntity<List<ProductVariantResponse>> res = restTemplate.exchange(
                "/api/v1/catalog/variants?q=" + query,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotEmpty();
        return res.getBody().get(0);
    }

    private CanonicalProductResponse findCanonical(HttpHeaders headers, String query) {
        ResponseEntity<List<CanonicalProductResponse>> res = restTemplate.exchange(
                "/api/v1/catalog/products?q=" + query,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotEmpty();
        return res.getBody().get(0);
    }

    private ProductVariantResponse findVariantByCanonical(HttpHeaders headers, UUID canonicalId) {
        ResponseEntity<List<ProductVariantResponse>> res = restTemplate.exchange(
                "/api/v1/catalog/products/" + canonicalId + "/variants",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<>() {
                }
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotEmpty();
        return res.getBody().get(0);
    }

    private void addItem(HttpHeaders headers, UUID listId, AddShoppingListItemRequest req) {
        ResponseEntity<String> res = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(req, headers),
                String.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private ReceiptDetailResponse postScan(String token, String accessKey, UUID storeId) {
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
        body.add("storeId", storeId.toString());

        ResponseEntity<ReceiptDetailResponse> res = restTemplate.exchange(
                "/api/v1/receipts/scan",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                ReceiptDetailResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return res.getBody();
    }

    private ConfirmReceiptResponse confirmReceipt(
            HttpHeaders headers,
            UUID receiptId,
            ConfirmReceiptRequest request
    ) {
        ResponseEntity<ConfirmReceiptResponse> res = restTemplate.exchange(
                "/api/v1/receipts/" + receiptId + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                ConfirmReceiptResponse.class
        );
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        return res.getBody();
    }
}
