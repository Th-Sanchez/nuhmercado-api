package com.nuhmercado.api.pricing.adapter;

import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.port.PriceSourceAdapter;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Adaptador responsável por converter os itens mapeados de uma notinha fiscal
 * em observações normalizadas de preço.
 */
@Component
public class ReceiptScanAdapter implements PriceSourceAdapter<Receipt> {

    @Override
    public PriceSource sourceType() {
        return PriceSource.RECEIPT_SCAN;
    }

    @Override
    public List<NormalizedPriceInput> extractObservations(Receipt receipt) {
        if (receipt == null || receipt.getStore() == null) {
            return List.of();
        }

        Instant observedAt = receipt.getPurchasedAt() != null ? receipt.getPurchasedAt() : Instant.now();
        List<NormalizedPriceInput> inputs = new ArrayList<>();

        for (ReceiptItem item : receipt.getItems()) {
            if (item.getProductVariant() == null) {
                continue;
            }
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (item.getTotalPrice() == null || item.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal effectiveUnitPrice = item.getTotalPrice()
                    .divide(item.getQuantity(), 2, RoundingMode.HALF_UP);
            if (effectiveUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            boolean isPromo = item.getDiscount() != null && item.getDiscount().compareTo(BigDecimal.ZERO) > 0;
            inputs.add(new NormalizedPriceInput(
                    receipt.getStore().getId(),
                    item.getProductVariant().getId(),
                    receipt.getId(),
                    effectiveUnitPrice,
                    isPromo,
                    PriceSource.RECEIPT_SCAN,
                    observedAt
            ));
        }

        return List.copyOf(inputs);
    }
}
