package com.nuhmercado.api.store.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateStoreRequest(
        @NotBlank(message = "Nome do mercado é obrigatório.")
        @Size(min = 2, max = 160, message = "Nome do mercado deve ter entre 2 e 160 caracteres.")
        String name,

        @Size(max = 100, message = "Rede deve ter no máximo 100 caracteres.")
        String chainName,

        String cnpj,

        @NotBlank(message = "Endereço é obrigatório.")
        @Size(max = 250, message = "Endereço deve ter no máximo 250 caracteres.")
        String address,

        @NotBlank(message = "Cidade é obrigatória.")
        @Size(max = 100, message = "Cidade deve ter no máximo 100 caracteres.")
        String city,

        @NotBlank(message = "UF é obrigatória.")
        @Size(min = 2, max = 2, message = "UF deve ter exatamente 2 letras.")
        String state,

        @DecimalMin(value = "-90.0", message = "Latitude deve ser maior ou igual a -90.")
        @DecimalMax(value = "90.0", message = "Latitude deve ser menor ou igual a 90.")
        @Digits(integer = 3, fraction = 6, message = "Latitude deve ter no máximo 6 casas decimais.")
        BigDecimal latitude,

        @DecimalMin(value = "-180.0", message = "Longitude deve ser maior ou igual a -180.")
        @DecimalMax(value = "180.0", message = "Longitude deve ser menor ou igual a 180.")
        @Digits(integer = 3, fraction = 6, message = "Longitude deve ter no máximo 6 casas decimais.")
        BigDecimal longitude
) {
}
