package com.nuhmercado.api.pricing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExternalFeedOfferItemRequest(
        UUID productVariantId,
        String ean,

        @NotNull(message = "Preço é obrigatório.")
        @DecimalMin(value = "0.01", message = "Preço deve ser maior que zero.")
        @Digits(integer = 10, fraction = 2, message = "Preço deve ter no máximo 2 casas decimais.")
        BigDecimal price,

        boolean promo,
        Instant observedAt
) {
}
