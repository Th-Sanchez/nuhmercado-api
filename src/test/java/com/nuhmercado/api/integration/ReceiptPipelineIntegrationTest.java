package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.dto.UndoListCheckRequest;
import com.nuhmercado.api.receipt.dto.UndoListCheckResponse;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.receipt.repository.ReceiptRepository;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import com.nuhmercado.api.shared.error.ReceiptExtractionFailedException;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.dto.AddShoppingListItemRequest;
import com.nuhmercado.api.shoppinglist.dto.CreateShoppingListRequest;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListDetailResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListItemResponse;
import com.nuhmercado.api.shoppinglist.dto.ShoppingListSummaryResponse;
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

class ReceiptPipelineIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID RICE_ID = UUID.fromString("22222222-2222-4222-8222-000000000001");
    private static final UUID COFFEE_ID = UUID.fromString("22222222-2222-4222-8222-000000000003");
    private static final UUID OIL_ID = UUID.fromString("22222222-2222-4222-8222-000000000005");
    private static final UUID MILK_ID = UUID.fromString("22222222-2222-4222-8222-000000000009");

    private static final UUID PILAO_500G_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000006");
    private static final UUID TIO_JOAO_5KG_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000002");
    private static final UUID ITALAC_1L_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000015");
    private static final UUID SOYA_900ML_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000010");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ReceiptRepository receiptRepository;

    @Autowired
    private StoreItemAliasRepository storeItemAliasRepository;

    @Autowired
    private PriceObservationRepository priceObservationRepository;

    @MockitoBean
    private ReceiptVisionExtractor receiptVisionExtractor;

    @BeforeEach
    void resetMock() {
        reset(receiptVisionExtractor);
    }

    @Test
    void shouldRunFullReceiptLifecycleWithPriceNormalizationAliasReuseAutoCheckAndUndo() {
        String token = registerUser("Receipt Owner");
        HttpHeaders jsonHeaders = jsonAuthHeaders(token);

        StoreResponse store = createStore(jsonHeaders, "22333444000155");
        UUID listId = createShoppingList(jsonHeaders, "Compras do Mês");

        ShoppingListItemResponse exactItem = addListItem(jsonHeaders, listId,
                new AddShoppingListItemRequest(COFFEE_ID, new BigDecimal("500"), "g", PreferenceMode.SPECIFIC_VARIANT, null, PILAO_500G_VARIANT_ID));
        addListItem(jsonHeaders, listId,
                new AddShoppingListItemRequest(RICE_ID, new BigDecimal("5"), "kg", PreferenceMode.SPECIFIC_BRANDS, List.of("Camil", "Tio João"), null));
        addListItem(jsonHeaders, listId,
                new AddShoppingListItemRequest(MILK_ID, new BigDecimal("1"), "L", PreferenceMode.CHEAPEST, null, null));
        addListItem(jsonHeaders, listId,
                new AddShoppingListItemRequest(OIL_ID, new BigDecimal("900"), "ml", PreferenceMode.SPECIFIC_BRANDS, List.of("Liza"), null));

        String accessKey1 = "35261222333444000155650010000000011000000001";
        Instant purchasedAt = Instant.parse("2026-12-18T18:00:00Z");
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                store.name(),
                store.cnpj(),
                purchasedAt,
                new BigDecimal("81.00"),
                List.of(
                        new ExtractedReceiptItem("C001", "CAFE PILAO 500G", new BigDecimal("2"), "UN",
                                new BigDecimal("20.00"), new BigDecimal("4.00"), new BigDecimal("36.00")),
                        new ExtractedReceiptItem("C002", "ARR TIO JOAO 5K", BigDecimal.ONE, "UN",
                                new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00")),
                        new ExtractedReceiptItem("C003", "LEITE ITALAC 1L", BigDecimal.ONE, "UN",
                                new BigDecimal("6.00"), BigDecimal.ZERO, new BigDecimal("6.00")),
                        new ExtractedReceiptItem("C004", "OLEO SOYA 900ML", BigDecimal.ONE, "UN",
                                new BigDecimal("9.00"), BigDecimal.ZERO, new BigDecimal("9.00"))
                ),
                Map.of("provider", "mock-it")
        ));

        // 1) Primeiro scan -> ainda sem alias
        ResponseEntity<ReceiptDetailResponse> scan1 = postScan(token, accessKey1, store.id());
        assertThat(scan1.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(scan1.getBody().status()).isEqualTo(ReceiptStatus.PENDING_REVIEW);
        assertThat(scan1.getBody().items()).allMatch(item -> !item.matchedByAlias());
        UUID receipt1Id = scan1.getBody().id();

        // 2) Confirmação -> grava preços normalizados, aprende aliases e dá baixa nos 4 itens
        ConfirmReceiptRequest confirmReq = new ConfirmReceiptRequest(
                store.id(),
                purchasedAt,
                new BigDecimal("81.00"),
                listId,
                true,
                List.of(
                        new ConfirmReceiptItemRequest("C001", "CAFE PILAO 500G", new BigDecimal("2"), "UN",
                                new BigDecimal("20.00"), new BigDecimal("4.00"), new BigDecimal("36.00"), PILAO_500G_VARIANT_ID),
                        new ConfirmReceiptItemRequest("C002", "ARR TIO JOAO 5K", BigDecimal.ONE, "UN",
                                new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"), TIO_JOAO_5KG_VARIANT_ID),
                        new ConfirmReceiptItemRequest("C003", "LEITE ITALAC 1L", BigDecimal.ONE, "UN",
                                new BigDecimal("6.00"), BigDecimal.ZERO, new BigDecimal("6.00"), ITALAC_1L_VARIANT_ID),
                        new ConfirmReceiptItemRequest("C004", "OLEO SOYA 900ML", BigDecimal.ONE, "UN",
                                new BigDecimal("9.00"), BigDecimal.ZERO, new BigDecimal("9.00"), SOYA_900ML_VARIANT_ID)
                )
        );
        ResponseEntity<ConfirmReceiptResponse> confirmed = restTemplate.exchange(
                "/api/v1/receipts/" + receipt1Id + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmReq, jsonHeaders),
                ConfirmReceiptResponse.class
        );
        assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(confirmed.getBody().receipt().status()).isEqualTo(ReceiptStatus.CONFIRMED);
        assertThat(confirmed.getBody().priceObservationsCreated()).isEqualTo(4);
        assertThat(confirmed.getBody().aliasesLearned()).isEqualTo(4);
        assertThat(confirmed.getBody().autoCheckedItems()).hasSize(4);
        assertThat(confirmed.getBody().autoCheckedItems())
                .anyMatch(item -> "EXACT_VARIANT".equals(item.matchType()) && !item.differentBrandWarning())
                .anyMatch(item -> "BRAND_MATCH".equals(item.matchType()) && !item.differentBrandWarning())
                .anyMatch(item -> "CANONICAL_MATCH".equals(item.matchType()) && !item.differentBrandWarning())
                .anyMatch(item -> "CANONICAL_DIFFERENT_BRAND".equals(item.matchType()) && item.differentBrandWarning());

        // Valida preço normalizado com desconto: 36 / 2 = 18.00 por pacote de 0.5kg -> 36.0000 / kg
        PriceObservation coffeeObs = priceObservationRepository
                .findFirstByStoreIdAndProductVariantIdOrderByObservedAtDesc(store.id(), PILAO_500G_VARIANT_ID)
                .orElseThrow();
        assertThat(coffeeObs.getPrice()).isEqualByComparingTo("18.00");
        assertThat(coffeeObs.getNormalizedUnitPrice()).isEqualByComparingTo("36.0000");
        assertThat(coffeeObs.isPromo()).isTrue();

        // Valida alias verificado
        StoreItemAlias learnedAlias = storeItemAliasRepository
                .findByStoreIdAndRawCode(store.id(), "C001")
                .orElseThrow();
        assertThat(learnedAlias.isVerifiedByUser()).isTrue();
        assertThat(learnedAlias.getProductVariant().getId()).isEqualTo(PILAO_500G_VARIANT_ID);

        // 3) Desfaz baixa de 1 item específico
        ResponseEntity<UndoListCheckResponse> undo = restTemplate.exchange(
                "/api/v1/receipts/" + receipt1Id + "/undo-list-check",
                HttpMethod.POST,
                new HttpEntity<>(new UndoListCheckRequest(listId, List.of(exactItem.id())), jsonHeaders),
                UndoListCheckResponse.class
        );
        assertThat(undo.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(undo.getBody().revertedCount()).isEqualTo(1);

        ResponseEntity<ShoppingListDetailResponse> reloadedList = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId,
                HttpMethod.GET,
                new HttpEntity<>(jsonHeaders),
                ShoppingListDetailResponse.class
        );
        assertThat(reloadedList.getBody().items())
                .filteredOn(i -> i.id().equals(exactItem.id()))
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.status()).isEqualTo(ShoppingListItemStatus.PENDING);
                    assertThat(i.boughtAt()).isNull();
                });

        // 4) Reconfirmação deve retornar 409 Conflict
        ResponseEntity<String> reconfirm = restTemplate.exchange(
                "/api/v1/receipts/" + receipt1Id + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmReq, jsonHeaders),
                String.class
        );
        assertThat(reconfirm.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // 5) Segundo scan no mesmo mercado com nova chave fiscal deve pré-associar via alias
        String accessKey2 = "35261222333444000155650010000000021000000002";
        ResponseEntity<ReceiptDetailResponse> scan2 = postScan(token, accessKey2, store.id());
        assertThat(scan2.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(scan2.getBody().items())
                .filteredOn(i -> "C001".equals(i.rawCode()))
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.matchedByAlias()).isTrue();
                    assertThat(i.productVariantId()).isEqualTo(PILAO_500G_VARIANT_ID);
                });

        // 6) Deduplicação por access_key deve retornar 409 antes de acionar a IA Vision
        reset(receiptVisionExtractor);
        ResponseEntity<String> duplicateScan = postScanRaw(token, accessKey1, store.id());
        assertThat(duplicateScan.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(receiptVisionExtractor, never()).extract(any(), anyString(), any());
    }

    @Test
    void shouldPersistFailedReceiptWhenVisionExtractionThrows() {
        String token = registerUser("Failed Scan User");
        String accessKey = "35261299888777000111650010000000091000000009";
        when(receiptVisionExtractor.extract(any(), anyString(), any()))
                .thenThrow(new ReceiptExtractionFailedException("Foto ilegível"));

        ResponseEntity<String> response = postScanRaw(token, accessKey, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        Receipt failed = receiptRepository.findByAccessKey(accessKey).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(ReceiptStatus.FAILED);
        assertThat(failed.getFailureReason()).isEqualTo("Foto ilegível");
    }

    @Test
    void shouldIsolateReceiptsBetweenUsers() {
        String tokenA = registerUser("Receipt A");
        String tokenB = registerUser("Receipt B");
        HttpHeaders headersB = jsonAuthHeaders(tokenB);

        String accessKey = "35261244555666000122650010000000101000000010";
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                "Coop", null, Instant.now(), new BigDecimal("10.00"),
                List.of(new ExtractedReceiptItem("01", "ITEM", BigDecimal.ONE, "UN",
                        new BigDecimal("10.00"), BigDecimal.ZERO, new BigDecimal("10.00"))),
                Map.of("provider", "mock")
        ));

        ResponseEntity<ReceiptDetailResponse> scan = postScan(tokenA, accessKey, null);
        assertThat(scan.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID receiptId = scan.getBody().id();

        ResponseEntity<String> getByB = restTemplate.exchange(
                "/api/v1/receipts/" + receiptId, HttpMethod.GET, new HttpEntity<>(headersB), String.class
        );
        assertThat(getByB.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private ResponseEntity<ReceiptDetailResponse> postScan(String accessToken, String accessKey, UUID storeId) {
        return restTemplate.exchange(
                "/api/v1/receipts/scan",
                HttpMethod.POST,
                buildScanEntity(accessToken, accessKey, storeId),
                ReceiptDetailResponse.class
        );
    }

    private ResponseEntity<String> postScanRaw(String accessToken, String accessKey, UUID storeId) {
        return restTemplate.exchange(
                "/api/v1/receipts/scan",
                HttpMethod.POST,
                buildScanEntity(accessToken, accessKey, storeId),
                String.class
        );
    }

    private HttpEntity<MultiValueMap<String, Object>> buildScanEntity(
            String accessToken,
            String accessKey,
            UUID storeId
    ) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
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
        body.add("qrCodeRaw", accessKey + "|20261218180000|81.00||ASSINATURA");
        if (storeId != null) {
            body.add("storeId", storeId.toString());
        }
        return new HttpEntity<>(body, headers);
    }

    private StoreResponse createStore(HttpHeaders headers, String cnpj) {
        ResponseEntity<StoreResponse> response = restTemplate.exchange(
                "/api/v1/stores",
                HttpMethod.POST,
                new HttpEntity<>(new CreateStoreRequest(
                        "Mercado Pipeline IT", "IT", cnpj, "Rua IT, 10", "São Caetano do Sul", "SP", null, null
                ), headers),
                StoreResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    private UUID createShoppingList(HttpHeaders headers, String name) {
        ResponseEntity<ShoppingListSummaryResponse> response = restTemplate.exchange(
                "/api/v1/shopping-lists",
                HttpMethod.POST,
                new HttpEntity<>(new CreateShoppingListRequest(name), headers),
                ShoppingListSummaryResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().id();
    }

    private ShoppingListItemResponse addListItem(
            HttpHeaders headers,
            UUID listId,
            AddShoppingListItemRequest req
    ) {
        ResponseEntity<ShoppingListItemResponse> response = restTemplate.exchange(
                "/api/v1/shopping-lists/" + listId + "/items",
                HttpMethod.POST,
                new HttpEntity<>(req, headers),
                ShoppingListItemResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    private String registerUser(String name) {
        String email = "receipt.it." + UUID.randomUUID() + "@nuhmercado.local";
        ResponseEntity<AuthResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/register",
                new RegisterRequest(name, email, "SenhaForte123!"),
                AuthResponse.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().accessToken();
    }

    private HttpHeaders jsonAuthHeaders(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
