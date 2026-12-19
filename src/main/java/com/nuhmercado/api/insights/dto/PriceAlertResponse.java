package com.nuhmercado.api.insights.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PriceAlertResponse(
        UUID id,
        UUID canonicalProductId,
        String canonicalProductName,
        BaseUnit baseUnit,
        UUID productVariantId,
        String productVariantName,
        BigDecimal targetNormalizedPrice,
        boolean active,
        boolean triggered,
        BigDecimal currentBestNormalizedPrice,
        BigDecimal currentBestPackagePrice,
        String currentBestStoreName,
        String currentBestVariantName,
        Instant currentBestObservedAt,
        Instant lastTriggeredAt,
        Instant createdAt
) {
}
