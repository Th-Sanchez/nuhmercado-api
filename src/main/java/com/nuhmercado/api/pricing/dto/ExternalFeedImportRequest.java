package com.nuhmercado.api.pricing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ExternalFeedImportRequest(
        @NotBlank(message = "Nome do feed é obrigatório.")
        String feedName,

        @NotNull(message = "Mercado é obrigatório.")
        UUID storeId,

        @NotEmpty(message = "Informe ao menos uma oferta no feed.")
        @Valid
        List<ExternalFeedOfferItemRequest> items
) {
}
