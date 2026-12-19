package com.nuhmercado.api.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.receipt.dto.ConfirmReceiptItemRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptRequest;
import com.nuhmercado.api.receipt.dto.ConfirmReceiptResponse;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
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

class CommunityAliasIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final UUID PILAO_500G_VARIANT_ID = UUID.fromString("33333333-3333-4333-8333-000000000006");

    @Autowired
    private TestRestTemplate restTemplate;

    @MockitoBean
    private ReceiptVisionExtractor receiptVisionExtractor;

    @BeforeEach
    void resetMock() {
        reset(receiptVisionExtractor);
    }

    @Test
    void shouldShareVerifiedAliasAcrossUsersWithFuzzyOcrVariation() {
        String tokenA = registerUser("Alias User A");
        String tokenB = registerUser("Alias User B");
        HttpHeaders headersA = jsonAuthHeaders(tokenA);

        StoreResponse store = createStore(headersA, "Mercado Alias Comunitário", "77888999000100");
        Instant now = Instant.parse("2026-12-19T14:00:00Z");

        // Usuário A escaneia e confirma "CAFE PILAO TRADICIONAL 500G"
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                store.name(), store.cnpj(), now, new BigDecimal("21.00"),
                List.of(new ExtractedReceiptItem("PIL01", "CAFE PILAO TRADICIONAL 500G", BigDecimal.ONE, "UN",
                        new BigDecimal("21.00"), BigDecimal.ZERO, new BigDecimal("21.00"))),
                Map.of("provider", "mock-alias-it")
        ));

        ReceiptDetailResponse scanA = postScan(tokenA, "35261277888999000100650010000003011000000301", store.id());
        ConfirmReceiptRequest confirmA = new ConfirmReceiptRequest(
                store.id(), now, new BigDecimal("21.00"), null, false,
                List.of(new ConfirmReceiptItemRequest("PIL01", "CAFE PILAO TRADICIONAL 500G", BigDecimal.ONE, "UN",
                        new BigDecimal("21.00"), BigDecimal.ZERO, new BigDecimal("21.00"), PILAO_500G_VARIANT_ID))
        );
        ResponseEntity<ConfirmReceiptResponse> confirmedA = restTemplate.exchange(
                "/api/v1/receipts/" + scanA.id() + "/confirm",
                HttpMethod.POST,
                new HttpEntity<>(confirmA, headersA),
                ConfirmReceiptResponse.class
        );
        assertThat(confirmedA.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(confirmedA.getBody().aliasesLearned()).isEqualTo(1);

        // Usuário B escaneia nova nota no mesmo mercado sem código e com grafia levemente variada
        when(receiptVisionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                store.name(), store.cnpj(), now.plusSeconds(3600), new BigDecimal("22.00"),
                List.of(new ExtractedReceiptItem(null, "CAFE PILAO TRAD 500G", BigDecimal.ONE, "UN",
                        new BigDecimal("22.00"), BigDecimal.ZERO, new BigDecimal("22.00"))),
                Map.of("provider", "mock-alias-it")
        ));

        ReceiptDetailResponse scanB = postScan(tokenB, "35261277888999000100650010000003021000000302", store.id());
        assertThat(scanB.items()).singleElement().satisfies(item -> {
            assertThat(item.matchedByAlias()).isTrue();
            assertThat(item.productVariantId()).isEqualTo(PILAO_500G_VARIANT_ID);
        });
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

    private StoreResponse createStore(HttpHeaders headers, String name, String cnpj) {
        CreateStoreRequest request = new CreateStoreRequest(
                name, "Rede Alias", cnpj, "Rua Alias, 10", "São Caetano do Sul", "SP",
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
        String email = "alias-" + UUID.randomUUID() + "@nuhmercado.local";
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
