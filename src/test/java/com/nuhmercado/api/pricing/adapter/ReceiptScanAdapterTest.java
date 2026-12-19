package com.nuhmercado.api.pricing.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptItem;
import com.nuhmercado.api.receipt.domain.ReceiptSourceType;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ReceiptScanAdapterTest {

    private final ReceiptScanAdapter adapter = new ReceiptScanAdapter();

    @Test
    void shouldExtractNormalizedInputsAndSkipUnmappedItems() {
        Store store = new Store("Coop", "Coop", null, "Av. Goiás", "São Caetano do Sul", "SP", null, null);
        UUID storeId = UUID.randomUUID();
        ReflectionTestUtils.setField(store, "id", storeId);

        CanonicalProduct coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        ProductVariant pilao = new ProductVariant(
                coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), null
        );
        UUID variantId = UUID.randomUUID();
        ReflectionTestUtils.setField(pilao, "id", variantId);

        Receipt receipt = new Receipt(UUID.randomUUID(), store, null, ReceiptSourceType.QR_AND_PHOTO);
        UUID receiptId = UUID.randomUUID();
        Instant purchasedAt = Instant.parse("2026-12-18T14:00:00Z");
        ReflectionTestUtils.setField(receipt, "id", receiptId);
        receipt.setPurchasedAt(purchasedAt);

        // 2 pacotes por R$ 36,00 total (com desconto de R$ 4,00) -> R$ 18,00 efetivo, promo = true
        receipt.addItem(new ReceiptItem(
                1, "001", "CAFE PILAO 500G", new BigDecimal("2"), "UN",
                new BigDecimal("20.00"), new BigDecimal("4.00"), new BigDecimal("36.00"), pilao
        ));
        // Item sem vínculo no catálogo -> deve ser ignorado
        receipt.addItem(new ReceiptItem(
                2, "002", "ITEM NAO MAPEADO", new BigDecimal("1"), "UN",
                new BigDecimal("10.00"), BigDecimal.ZERO, new BigDecimal("10.00"), null
        ));

        List<NormalizedPriceInput> result = adapter.extractObservations(receipt);

        assertThat(adapter.sourceType()).isEqualTo(PriceSource.RECEIPT_SCAN);
        assertThat(result).hasSize(1);
        NormalizedPriceInput input = result.get(0);
        assertThat(input.storeId()).isEqualTo(storeId);
        assertThat(input.productVariantId()).isEqualTo(variantId);
        assertThat(input.receiptId()).isEqualTo(receiptId);
        assertThat(input.effectivePrice()).isEqualByComparingTo("18.00");
        assertThat(input.promo()).isTrue();
        assertThat(input.source()).isEqualTo(PriceSource.RECEIPT_SCAN);
        assertThat(input.observedAt()).isEqualTo(purchasedAt);
    }
}
