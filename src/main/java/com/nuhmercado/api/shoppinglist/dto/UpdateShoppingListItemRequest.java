package com.nuhmercado.api.shoppinglist.dto;

import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record UpdateShoppingListItemRequest(
        @DecimalMin(value = "0.001", message = "Quantidade desejada deve ser maior que zero.")
        @Digits(integer = 9, fraction = 3, message = "Quantidade deve ter no máximo 3 casas decimais.")
        BigDecimal desiredQuantity,

        String desiredUnit,

        PreferenceMode preferenceMode,

        List<String> preferredBrands,

        UUID preferredVariantId,

        ShoppingListItemStatus status
) {
}
