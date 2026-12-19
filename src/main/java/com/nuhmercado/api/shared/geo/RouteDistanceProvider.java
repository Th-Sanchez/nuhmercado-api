package com.nuhmercado.api.shared.geo;

import java.math.BigDecimal;

/**
 * Porta desacoplada para estimativa de distância e tempo entre coordenadas.
 */
public interface RouteDistanceProvider {

    RouteEstimate estimate(
            BigDecimal originLat,
            BigDecimal originLng,
            BigDecimal destLat,
            BigDecimal destLng
    );
}
