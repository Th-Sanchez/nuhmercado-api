package com.nuhmercado.api.store.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StoreReviewItemResponse(
        UUID id,
        UUID storeId,
        String authorDisplayName,
        boolean mine,
        int cleanlinessRating,
        int infrastructureRating,
        int productQualityRating,
        int serviceCheckoutRating,
        BigDecimal overallRating,
        String comment,
        Instant createdAt,
        Instant updatedAt
) {
}
