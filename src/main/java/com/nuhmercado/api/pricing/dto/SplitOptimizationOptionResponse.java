package com.nuhmercado.api.pricing.dto;

import java.math.BigDecimal;
import java.util.List;

public record SplitOptimizationOptionResponse(
        List<SplitStoreStopResponse> stops,
        BigDecimal totalRouteDistanceKm,
        Integer estimatedTotalMinutes,
        BigDecimal itemsSubtotal,
        BigDecimal travelCost,
        BigDecimal timeCost,
        BigDecimal secondStopPenalty,
        BigDecimal effectiveCost,
        BigDecimal savingsVsBestSingleStore,
        BigDecimal minSplitSavingsThreshold,
        boolean recommended,
        int totalPendingItems,
        int matchedItemsCount,
        int estimatedItemsCount,
        int unavailableItemsCount,
        BigDecimal coveragePercent
) {
}
