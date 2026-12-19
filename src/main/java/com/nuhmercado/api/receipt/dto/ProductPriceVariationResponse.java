package com.nuhmercado.api.receipt.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductPriceVariationResponse(
        UUID canonicalProductId,
        String canonicalProductName,
        BaseUnit baseUnit,
        BigDecimal latestNormalizedPrice,
        BigDecimal latestPackagePrice,
        String latestVariantName,
        String latestStoreName,
        Instant latestObservedAt,
        BigDecimal previousNormalizedPrice,
        Instant previousObservedAt,
        BigDecimal variationPercent,
        int observationCount
) {
}
