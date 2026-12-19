package com.nuhmercado.api.receipt.dto;

import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReceiptSummaryResponse(
        UUID id,
        UUID storeId,
        String storeName,
        Instant purchasedAt,
        BigDecimal totalAmount,
        int itemsCount,
        ReceiptStatus status
) {
    public static ReceiptSummaryResponse from(Receipt receipt, int itemsCount) {
        Store store = receipt.getStore();
        return new ReceiptSummaryResponse(
                receipt.getId(),
                store != null ? store.getId() : null,
                store != null ? store.getName() : null,
                receipt.getPurchasedAt(),
                receipt.getTotalAmount() != null ? receipt.getTotalAmount() : BigDecimal.ZERO,
                itemsCount,
                receipt.getStatus()
        );
    }
}
