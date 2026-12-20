package com.nuhmercado.api.pricing.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record StoreOptimizationOptionResponse(
        UUID storeId,
        String storeName,
        String chainName,
        String address,
        String city,
        BigDecimal distanceKm,
        BigDecimal roundTripDistanceKm,
        Integer estimatedOneWayMinutes,
        Integer estimatedRoundTripMinutes,
        BigDecimal itemsSubtotal,
        BigDecimal travelCost,
        BigDecimal timeCost,
        BigDecimal effectiveCost,
        int totalPendingItems,
        int matchedItemsCount,
        int estimatedItemsCount,
        int unavailableItemsCount,
        BigDecimal coveragePercent,
        boolean eligible,
        BigDecimal averageRating,
        long ratingsCount,
        List<OptimizedItemBreakdownResponse> items
) {
}
