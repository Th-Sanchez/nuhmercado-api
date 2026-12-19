package com.nuhmercado.api.catalog.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CanonicalProductDetailResponse(
        UUID id,
        String name,
        String category,
        BaseUnit baseUnit,
        List<String> availableBrands,
        List<ProductVariantResponse> variants,
        Instant createdAt,
        Instant updatedAt
) {
    public static CanonicalProductDetailResponse from(
            CanonicalProduct product,
            List<ProductVariantResponse> variants
    ) {
        List<String> brands = variants.stream()
                .map(ProductVariantResponse::brand)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        return new CanonicalProductDetailResponse(
                product.getId(),
                product.getName(),
                product.getCategory(),
                product.getBaseUnit(),
                brands,
                variants,
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
