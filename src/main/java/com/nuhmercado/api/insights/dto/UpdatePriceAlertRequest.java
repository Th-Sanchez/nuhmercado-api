package com.nuhmercado.api.insights.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;

public record UpdatePriceAlertRequest(
        @DecimalMin(value = "0.01", message = "Preço-alvo deve ser maior que zero.")
        @Digits(integer = 10, fraction = 4, message = "Preço-alvo deve ter no máximo 4 casas decimais.")
        BigDecimal targetNormalizedPrice,

        Boolean active
) {
}
