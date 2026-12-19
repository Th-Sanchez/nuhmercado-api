package com.nuhmercado.api.receipt.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record ConfirmReceiptItemRequest(
        String rawCode,

        @NotBlank(message = "Descrição do item é obrigatória.")
        String rawDescription,

        @NotNull(message = "Quantidade é obrigatória.")
        @DecimalMin(value = "0.001", message = "Quantidade deve ser maior que zero.")
        BigDecimal quantity,

        String unit,

        @NotNull(message = "Preço unitário é obrigatório.")
        @DecimalMin(value = "0.00", message = "Preço unitário não pode ser negativo.")
        BigDecimal unitPrice,

        @DecimalMin(value = "0.00", message = "Desconto não pode ser negativo.")
        BigDecimal discount,

        @NotNull(message = "Preço total é obrigatório.")
        @DecimalMin(value = "0.00", message = "Preço total não pode ser negativo.")
        BigDecimal totalPrice,

        UUID productVariantId
) {
}
