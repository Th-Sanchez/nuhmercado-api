package com.nuhmercado.api.pricing.dto;

import java.util.List;
import java.util.UUID;

public record ExternalFeedImportResponse(
        String feedName,
        UUID storeId,
        String storeName,
        int totalReceived,
        int importedCount,
        int skippedCount,
        List<String> skippedReasons,
        List<PriceOfferResponse> offers
) {
}
