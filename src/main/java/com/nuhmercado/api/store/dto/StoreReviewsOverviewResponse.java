package com.nuhmercado.api.store.dto;

import java.util.List;
import java.util.UUID;

public record StoreReviewsOverviewResponse(
        UUID storeId,
        String storeName,
        StoreRatingSummaryResponse summary,
        StoreReviewItemResponse myReview,
        List<StoreReviewItemResponse> reviews
) {
}
