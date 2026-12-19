package com.nuhmercado.api.insights.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record CreatePriceAlertRequest(
        @NotNull(message = "Produto canônico é obrigatório.")
        UUID canonicalProductId,

        UUID productVariantId,

        @NotNull(message = "Preço-alvo é obrigatório.")
        @DecimalMin(value = "0.01", message = "Preço-alvo deve ser maior que zero.")
        @Digits(integer = 10, fraction = 4, message = "Preço-alvo deve ter no máximo 4 casas decimais.")
        BigDecimal targetNormalizedPrice
) {
}
