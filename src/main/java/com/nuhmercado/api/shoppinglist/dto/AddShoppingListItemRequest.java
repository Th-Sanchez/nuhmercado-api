package com.nuhmercado.api.shoppinglist.dto;

import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AddShoppingListItemRequest(
        @NotNull(message = "Produto canônico é obrigatório.")
        UUID canonicalProductId,

        @NotNull(message = "Quantidade desejada é obrigatória.")
        @DecimalMin(value = "0.001", message = "Quantidade desejada deve ser maior que zero.")
        @Digits(integer = 9, fraction = 3, message = "Quantidade deve ter no máximo 3 casas decimais.")
        BigDecimal desiredQuantity,

        @NotBlank(message = "Unidade desejada é obrigatória.")
        String desiredUnit,

        @NotNull(message = "Modo de preferência é obrigatório.")
        PreferenceMode preferenceMode,

        List<String> preferredBrands,

        UUID preferredVariantId
) {
}
