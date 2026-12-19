package com.nuhmercado.api.receipt.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record StoreSpendingBreakdown(
        UUID storeId,
        String storeName,
        int receiptCount,
        BigDecimal totalSpent,
        BigDecimal percentageOfTotal
) {
}
