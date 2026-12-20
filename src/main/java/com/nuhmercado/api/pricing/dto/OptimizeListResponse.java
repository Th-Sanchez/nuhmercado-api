package com.nuhmercado.api.pricing.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OptimizeListResponse(
        UUID shoppingListId,
        String shoppingListName,
        int totalPendingItems,
        BigDecimal originLatitude,
        BigDecimal originLongitude,
        BigDecimal maxRadiusKm,
        BigDecimal costPerKm,
        BigDecimal timePenaltyPerMin,
        BigDecimal savingsVsAverage,
        BigDecimal savingsVsWorst,
        StoreOptimizationOptionResponse bestStore,
        List<StoreOptimizationOptionResponse> eligibleStores,
        List<StoreOptimizationOptionResponse> insufficientCoverageStores,
        BigDecimal minSplitSavings,
        BigDecimal minRating,
        SplitOptimizationOptionResponse bestSplitOption
) {
}
