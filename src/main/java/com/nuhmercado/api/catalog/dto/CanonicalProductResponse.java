package com.nuhmercado.api.catalog.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import java.time.Instant;
import java.util.UUID;

public record CanonicalProductResponse(
        UUID id,
        String name,
        String category,
        BaseUnit baseUnit,
        Instant createdAt,
        Instant updatedAt
) {
    public static CanonicalProductResponse from(CanonicalProduct product) {
        return new CanonicalProductResponse(
                product.getId(),
                product.getName(),
                product.getCategory(),
                product.getBaseUnit(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
