package com.nuhmercado.api.pricing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ManualPriceObservationRequest(
        @NotNull(message = "Mercado é obrigatório.")
        UUID storeId,

        @NotNull(message = "Variante do produto é obrigatória.")
        UUID productVariantId,

        @NotNull(message = "Preço é obrigatório.")
        @DecimalMin(value = "0.01", message = "Preço deve ser maior que zero.")
        @Digits(integer = 10, fraction = 2, message = "Preço deve ter no máximo 2 casas decimais.")
        BigDecimal price,

        boolean promo,

        Instant observedAt
) {
}
