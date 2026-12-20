package com.nuhmercado.api.store.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpsertStoreReviewRequest(
        @NotNull(message = "Nota de limpeza é obrigatória.")
        @Min(value = 1, message = "Nota de limpeza deve ser entre 1 e 5.")
        @Max(value = 5, message = "Nota de limpeza deve ser entre 1 e 5.")
        Integer cleanlinessRating,

        @NotNull(message = "Nota de infraestrutura é obrigatória.")
        @Min(value = 1, message = "Nota de infraestrutura deve ser entre 1 e 5.")
        @Max(value = 5, message = "Nota de infraestrutura deve ser entre 1 e 5.")
        Integer infrastructureRating,

        @NotNull(message = "Nota de qualidade dos produtos é obrigatória.")
        @Min(value = 1, message = "Nota de qualidade dos produtos deve ser entre 1 e 5.")
        @Max(value = 5, message = "Nota de qualidade dos produtos deve ser entre 1 e 5.")
        Integer productQualityRating,

        @NotNull(message = "Nota de atendimento e caixa é obrigatória.")
        @Min(value = 1, message = "Nota de atendimento e caixa deve ser entre 1 e 5.")
        @Max(value = 5, message = "Nota de atendimento e caixa deve ser entre 1 e 5.")
        Integer serviceCheckoutRating,

        @Size(max = 500, message = "Comentário deve ter no máximo 500 caracteres.")
        String comment
) {
}
