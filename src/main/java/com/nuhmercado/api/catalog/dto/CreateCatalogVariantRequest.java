package com.nuhmercado.api.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateCatalogVariantRequest(
        @NotNull(message = "Produto canônico é obrigatório.")
        UUID canonicalProductId,

        @NotBlank(message = "Marca é obrigatória.")
        @Size(min = 1, max = 100, message = "Marca deve ter entre 1 e 100 caracteres.")
        String brand,

        @NotBlank(message = "Nome da variante é obrigatório.")
        @Size(min = 2, max = 180, message = "Nome da variante deve ter entre 2 e 180 caracteres.")
        String variantName,

        @NotNull(message = "Quantidade da embalagem é obrigatória.")
        @DecimalMin(value = "0.001", message = "Quantidade da embalagem deve ser maior que zero.")
        @Digits(integer = 9, fraction = 3, message = "Quantidade da embalagem deve ter no máximo 3 casas decimais.")
        BigDecimal packageQuantity,

        @NotBlank(message = "Unidade da embalagem é obrigatória (g, kg, ml, L ou un).")
        String packageUnit,

        String ean
) {
}
