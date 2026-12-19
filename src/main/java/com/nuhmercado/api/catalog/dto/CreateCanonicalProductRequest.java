package com.nuhmercado.api.catalog.dto;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCanonicalProductRequest(
        @NotBlank(message = "Nome do produto é obrigatório.")
        @Size(min = 2, max = 160, message = "Nome do produto deve ter entre 2 e 160 caracteres.")
        String name,

        @NotBlank(message = "Categoria é obrigatória.")
        @Size(min = 2, max = 80, message = "Categoria deve ter entre 2 e 80 caracteres.")
        String category,

        @NotNull(message = "Unidade base é obrigatória (KG, L ou UN).")
        BaseUnit baseUnit
) {
}
