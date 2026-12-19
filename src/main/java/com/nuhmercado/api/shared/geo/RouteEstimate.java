package com.nuhmercado.api.shared.geo;

import java.math.BigDecimal;

public record RouteEstimate(
        BigDecimal straightLineKm,
        BigDecimal oneWayKm,
        BigDecimal roundTripKm,
        int oneWayMinutes,
        int roundTripMinutes
) {
}
