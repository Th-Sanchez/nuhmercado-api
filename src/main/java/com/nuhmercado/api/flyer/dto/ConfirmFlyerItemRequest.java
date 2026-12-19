package com.nuhmercado.api.flyer.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record ConfirmFlyerItemRequest(
        @NotBlank(message = "Descrição da oferta é obrigatória.")
        String rawDescription,

        @NotNull(message = "Preço promocional é obrigatório.")
        @DecimalMin(value = "0.01", message = "Preço promocional deve ser maior que zero.")
        @Digits(integer = 10, fraction = 2, message = "Preço promocional deve ter no máximo 2 casas decimais.")
        BigDecimal promoPrice,

        UUID productVariantId
) {
}
