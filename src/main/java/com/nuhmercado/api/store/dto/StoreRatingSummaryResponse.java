package com.nuhmercado.api.store.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record StoreRatingSummaryResponse(
        UUID storeId,
        long ratingsCount,
        BigDecimal averageRating,
        BigDecimal averageCleanliness,
        BigDecimal averageInfrastructure,
        BigDecimal averageProductQuality,
        BigDecimal averageServiceCheckout
) {
    public static StoreRatingSummaryResponse empty(UUID storeId) {
        return new StoreRatingSummaryResponse(storeId, 0L, null, null, null, null, null);
    }
}
