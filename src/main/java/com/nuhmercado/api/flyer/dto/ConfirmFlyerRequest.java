package com.nuhmercado.api.flyer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ConfirmFlyerRequest(
        UUID storeId,
        LocalDate validUntil,
        @NotEmpty(message = "Informe ao menos uma oferta para publicar.")
        @Valid
        List<ConfirmFlyerItemRequest> items
) {
}
