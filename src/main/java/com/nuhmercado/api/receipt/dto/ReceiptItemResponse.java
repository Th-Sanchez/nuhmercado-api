package com.nuhmercado.api.receipt.dto;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.receipt.domain.ReceiptItem;
import java.math.BigDecimal;
import java.util.UUID;

public record ReceiptItemResponse(
        UUID id,
        int lineNumber,
        String rawCode,
        String rawDescription,
        BigDecimal quantity,
        String unit,
        BigDecimal unitPrice,
        BigDecimal discount,
        BigDecimal totalPrice,
        UUID productVariantId,
        String productVariantName,
        String productVariantBrand,
        UUID canonicalProductId,
        String canonicalProductName,
        boolean matchedByAlias
) {
    public static ReceiptItemResponse from(ReceiptItem item, boolean matchedByAlias) {
        ProductVariant variant = item.getProductVariant();
        return new ReceiptItemResponse(
                item.getId(),
                item.getLineNumber(),
                item.getRawCode(),
                item.getRawDescription(),
                item.getQuantity(),
                item.getUnit(),
                item.getUnitPrice(),
                item.getDiscount(),
                item.getTotalPrice(),
                variant != null ? variant.getId() : null,
                variant != null ? variant.getVariantName() : null,
                variant != null ? variant.getBrand() : null,
                variant != null ? variant.getCanonicalProduct().getId() : null,
                variant != null ? variant.getCanonicalProduct().getName() : null,
                matchedByAlias
        );
    }
}
