package com.nuhmercado.api.user.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateUserProfileRequest(
        @Size(min = 2, max = 120, message = "Nome deve ter entre 2 e 120 caracteres.")
        String name,

        @DecimalMin(value = "-90.0", message = "Latitude deve ser maior ou igual a -90.")
        @DecimalMax(value = "90.0", message = "Latitude deve ser menor ou igual a 90.")
        @Digits(integer = 3, fraction = 6, message = "Latitude deve ter no máximo 6 casas decimais.")
        BigDecimal defaultLatitude,

        @DecimalMin(value = "-180.0", message = "Longitude deve ser maior ou igual a -180.")
        @DecimalMax(value = "180.0", message = "Longitude deve ser menor ou igual a 180.")
        @Digits(integer = 3, fraction = 6, message = "Longitude deve ter no máximo 6 casas decimais.")
        BigDecimal defaultLongitude,

        @DecimalMin(value = "0.00", message = "Custo por km não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "Custo por km deve ter no máximo 2 casas decimais.")
        BigDecimal costPerKm,

        @DecimalMin(value = "0.00", message = "Penalidade de tempo não pode ser negativa.")
        @Digits(integer = 8, fraction = 2, message = "Penalidade de tempo deve ter no máximo 2 casas decimais.")
        BigDecimal timePenaltyPerMin,

        @DecimalMin(value = "0.01", message = "Raio máximo deve ser maior que zero.")
        @Digits(integer = 4, fraction = 2, message = "Raio máximo deve ter no máximo 2 casas decimais.")
        BigDecimal maxRadiusKm,

        @DecimalMin(value = "0.00", message = "Economia mínima para dividir compra não pode ser negativa.")
        @Digits(integer = 8, fraction = 2, message = "Economia mínima deve ter no máximo 2 casas decimais.")
        BigDecimal minSplitSavings
) {
}
