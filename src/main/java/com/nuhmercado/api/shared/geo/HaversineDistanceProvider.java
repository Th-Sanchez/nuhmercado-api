package com.nuhmercado.api.shared.geo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class HaversineDistanceProvider implements RouteDistanceProvider {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double URBAN_FACTOR = 1.25;
    private static final double AVERAGE_URBAN_SPEED_KMH = 24.0;

    @Override
    public RouteEstimate estimate(
            BigDecimal originLat,
            BigDecimal originLng,
            BigDecimal destLat,
            BigDecimal destLng
    ) {
        validateCoordinates(originLat, originLng, "origem");
        validateCoordinates(destLat, destLng, "destino");

        double lat1 = Math.toRadians(originLat.doubleValue());
        double lon1 = Math.toRadians(originLng.doubleValue());
        double lat2 = Math.toRadians(destLat.doubleValue());
        double lon2 = Math.toRadians(destLng.doubleValue());

        double deltaLat = lat2 - lat1;
        double deltaLon = lon2 - lon1;

        double a = Math.sin(deltaLat / 2.0) * Math.sin(deltaLat / 2.0)
                + Math.cos(lat1) * Math.cos(lat2)
                * Math.sin(deltaLon / 2.0) * Math.sin(deltaLon / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0.0, 1.0 - a)));

        double straightLine = EARTH_RADIUS_KM * c;
        double oneWay = straightLine * URBAN_FACTOR;
        double roundTrip = oneWay * 2.0;

        int oneWayMinutes = straightLine == 0.0
                ? 0
                : Math.max(1, (int) Math.round((oneWay / AVERAGE_URBAN_SPEED_KMH) * 60.0));

        return new RouteEstimate(
                BigDecimal.valueOf(straightLine).setScale(2, RoundingMode.HALF_UP),
                BigDecimal.valueOf(oneWay).setScale(2, RoundingMode.HALF_UP),
                BigDecimal.valueOf(roundTrip).setScale(2, RoundingMode.HALF_UP),
                oneWayMinutes,
                oneWayMinutes * 2
        );
    }

    public static void validateCoordinates(BigDecimal latitude, BigDecimal longitude, String label) {
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException("Coordenadas de " + label + " são obrigatórias.");
        }
        if (latitude.compareTo(BigDecimal.valueOf(-90)) < 0 || latitude.compareTo(BigDecimal.valueOf(90)) > 0) {
            throw new IllegalArgumentException("Latitude de " + label + " deve estar entre -90 e 90.");
        }
        if (longitude.compareTo(BigDecimal.valueOf(-180)) < 0 || longitude.compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new IllegalArgumentException("Longitude de " + label + " deve estar entre -180 e 180.");
        }
    }
}
