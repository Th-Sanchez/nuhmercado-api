package com.nuhmercado.api.receipt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import com.nuhmercado.api.receipt.dto.ReceiptDetailResponse;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.receipt.repository.ReceiptRepository;
import com.nuhmercado.api.receipt.repository.StoreItemAliasRepository;
import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ReceiptExtractionFailedException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionOperations;

@ExtendWith(MockitoExtension.class)
class ReceiptScanServiceTest {

    @Mock
    private ReceiptRepository receiptRepository;

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private StoreItemAliasRepository storeItemAliasRepository;

    @Mock
    private ReceiptVisionExtractor visionExtractor;

    private ReceiptScanService service;
    private MockMultipartFile imageFile;

    @BeforeEach
    void setUp() {
        service = new ReceiptScanService(
                receiptRepository,
                storeRepository,
                new StoreAliasResolutionService(storeItemAliasRepository),
                new QrCodeMetadataParser(),
                visionExtractor,
                TransactionOperations.withoutTransaction()
        );
        imageFile = new MockMultipartFile("image", "nota.jpg", "image/jpeg", new byte[]{1, 2, 3, 4});
    }

    @Test
    void shouldRejectDuplicateAccessKeyBeforeCallingVisionApi() {
        String key = "35261212345678000195650010000012341000012345";
        when(receiptRepository.existsByAccessKey(key)).thenReturn(true);

        assertThatThrownBy(() -> service.scanReceipt(UUID.randomUUID(), imageFile, key, null, null))
                .isInstanceOf(ConflictException.class);

        verify(visionExtractor, never()).extract(any(), anyString(), any());
    }

    @Test
    void shouldSaveFailedReceiptWhenVisionExtractionFails() {
        when(visionExtractor.extract(any(), anyString(), any()))
                .thenThrow(new ReceiptExtractionFailedException("Imagem borrada"));
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.scanReceipt(UUID.randomUUID(), imageFile, null, null, null))
                .isInstanceOf(ReceiptExtractionFailedException.class);

        ArgumentCaptor<Receipt> captor = ArgumentCaptor.forClass(Receipt.class);
        verify(receiptRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(ReceiptStatus.FAILED);
        assertThat(captor.getValue().getFailureReason()).isEqualTo("Imagem borrada");
    }

    @Test
    void shouldPreAssociateItemsUsingStoreAliasesAndSavePendingReview() {
        Store store = new Store("Coop", "Coop", "12345678000195", "Av. Goiás", "São Caetano do Sul", "SP", null, null);
        UUID storeId = UUID.randomUUID();
        ReflectionTestUtils.setField(store, "id", storeId);

        CanonicalProduct coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(coffee, "id", UUID.randomUUID());
        ProductVariant pilao = new ProductVariant(
                coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), null
        );
        UUID variantId = UUID.randomUUID();
        ReflectionTestUtils.setField(pilao, "id", variantId);

        String key = "35261212345678000195650010000012341000012345";
        when(receiptRepository.existsByAccessKey(key)).thenReturn(false);
        when(visionExtractor.extract(any(), anyString(), any())).thenReturn(new ExtractedReceiptData(
                "Coop",
                "12345678000195",
                Instant.now(),
                new BigDecimal("25.00"),
                List.of(new ExtractedReceiptItem(
                        "002", "CAFE PILAO 500G", BigDecimal.ONE, "UN",
                        new BigDecimal("25.00"), BigDecimal.ZERO, new BigDecimal("25.00")
                )),
                Map.of("provider", "mock")
        ));
        when(storeRepository.findByCnpj("12345678000195")).thenReturn(Optional.of(store));
        when(storeItemAliasRepository.findByStoreIdAndRawCode(storeId, "002"))
                .thenReturn(Optional.of(new StoreItemAlias(store, "002", "CAFE PILAO 500G", pilao, BigDecimal.ONE, true)));
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(inv -> {
            Receipt r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", UUID.randomUUID());
            return r;
        });

        ReceiptDetailResponse response = service.scanReceipt(UUID.randomUUID(), imageFile, key, null, null);

        assertThat(response.status()).isEqualTo(ReceiptStatus.PENDING_REVIEW);
        assertThat(response.storeId()).isEqualTo(storeId);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).matchedByAlias()).isTrue();
        assertThat(response.items().get(0).productVariantId()).isEqualTo(variantId);
    }
}
