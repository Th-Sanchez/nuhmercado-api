package com.nuhmercado.api.pricing.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SplitStoreStopResponse(
        int stopOrder,
        UUID storeId,
        String storeName,
        String chainName,
        String address,
        String city,
        int itemsCount,
        int matchedItemsCount,
        int estimatedItemsCount,
        int unavailableItemsCount,
        BigDecimal itemsSubtotal,
        BigDecimal averageRating,
        long ratingsCount,
        List<OptimizedItemBreakdownResponse> items
) {
}
