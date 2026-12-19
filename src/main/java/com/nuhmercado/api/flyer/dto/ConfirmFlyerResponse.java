package com.nuhmercado.api.flyer.dto;

public record ConfirmFlyerResponse(
        FlyerDetailResponse flyer,
        int priceObservationsCreated
) {
}
