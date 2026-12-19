package com.nuhmercado.api.flyer.dto;

import com.nuhmercado.api.flyer.domain.FlyerImportItem;
import java.math.BigDecimal;
import java.util.UUID;

public record FlyerItemResponse(
        UUID id,
        int lineNumber,
        String rawDescription,
        BigDecimal promoPrice,
        UUID productVariantId,
        String productVariantName,
        String canonicalProductName
) {
    public static FlyerItemResponse from(FlyerImportItem item) {
        UUID variantId = null;
        String variantName = null;
        String canonicalName = null;
        if (item.getProductVariant() != null) {
            variantId = item.getProductVariant().getId();
            variantName = item.getProductVariant().getVariantName();
            if (item.getProductVariant().getCanonicalProduct() != null) {
                canonicalName = item.getProductVariant().getCanonicalProduct().getName();
            }
        }
        return new FlyerItemResponse(
                item.getId(),
                item.getLineNumber(),
                item.getRawDescription(),
                item.getPromoPrice(),
                variantId,
                variantName,
                canonicalName
        );
    }
}
