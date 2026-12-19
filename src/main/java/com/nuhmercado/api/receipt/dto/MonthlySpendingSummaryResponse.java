package com.nuhmercado.api.receipt.dto;

import java.math.BigDecimal;
import java.util.List;

public record MonthlySpendingSummaryResponse(
        int year,
        int month,
        BigDecimal totalSpent,
        int receiptCount,
        BigDecimal averageTicket,
        List<StoreSpendingBreakdown> byStore
) {
}
