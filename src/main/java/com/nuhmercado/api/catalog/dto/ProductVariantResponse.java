package com.nuhmercado.api.catalog.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductVariantResponse(
        UUID id,
        UUID canonicalProductId,
        BaseUnit baseUnit,
        String brand,
        String variantName,
        BigDecimal packageQuantity,
        String packageUnit,
        BigDecimal baseQuantity,
        String ean,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProductVariantResponse from(ProductVariant variant) {
        return new ProductVariantResponse(
                variant.getId(),
                variant.getCanonicalProduct().getId(),
                variant.getCanonicalProduct().getBaseUnit(),
                variant.getBrand(),
                variant.getVariantName(),
                variant.getPackageQuantity(),
                variant.getPackageUnit(),
                variant.getBaseQuantity(),
                variant.getEan(),
                variant.getCreatedAt(),
                variant.getUpdatedAt()
        );
    }
}
