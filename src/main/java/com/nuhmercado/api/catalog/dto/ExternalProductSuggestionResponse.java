package com.nuhmercado.api.catalog.dto;

import java.math.BigDecimal;

public record ExternalProductSuggestionResponse(
        String source,
        String productName,
        String brand,
        BigDecimal packageQuantity,
        String packageUnit,
        String category
) {
}
