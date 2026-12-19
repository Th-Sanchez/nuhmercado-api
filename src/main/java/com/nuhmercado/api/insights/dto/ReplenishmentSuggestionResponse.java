package com.nuhmercado.api.insights.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReplenishmentSuggestionResponse(
        UUID canonicalProductId,
        String canonicalProductName,
        BaseUnit baseUnit,
        BigDecimal suggestedQuantity,
        String suggestedUnit,
        int purchaseCount,
        long averageIntervalDays,
        long daysSinceLastPurchase,
        long daysUntilDue,
        boolean dueNow,
        Instant lastPurchasedAt,
        String lastStoreName,
        String lastVariantName
) {
}
