package com.nuhmercado.api.shared.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class HaversineDistanceProviderTest {

    private final HaversineDistanceProvider provider = new HaversineDistanceProvider();

    @Test
    void shouldReturnZeroForIdenticalCoordinates() {
        RouteEstimate estimate = provider.estimate(
                new BigDecimal("-23.622900"), new BigDecimal("-46.554800"),
                new BigDecimal("-23.622900"), new BigDecimal("-46.554800")
        );

        assertThat(estimate.straightLineKm()).isEqualByComparingTo("0.00");
        assertThat(estimate.oneWayKm()).isEqualByComparingTo("0.00");
        assertThat(estimate.roundTripKm()).isEqualByComparingTo("0.00");
        assertThat(estimate.oneWayMinutes()).isZero();
        assertThat(estimate.roundTripMinutes()).isZero();
    }

    @Test
    void shouldEstimateSymmetricUrbanRoundTripWithinSaoCaetano() {
        BigDecimal centroLat = new BigDecimal("-23.622900");
        BigDecimal centroLng = new BigDecimal("-46.554800");
        BigDecimal barcelonaLat = new BigDecimal("-23.619500");
        BigDecimal barcelonaLng = new BigDecimal("-46.544100");

        RouteEstimate ab = provider.estimate(centroLat, centroLng, barcelonaLat, barcelonaLng);
        RouteEstimate ba = provider.estimate(barcelonaLat, barcelonaLng, centroLat, centroLng);

        assertThat(ab.straightLineKm()).isBetween(new BigDecimal("0.80"), new BigDecimal("1.50"));
        assertThat(ab.oneWayKm()).isGreaterThan(ab.straightLineKm());
        assertThat(ab.roundTripKm()).isEqualByComparingTo(ab.oneWayKm().multiply(BigDecimal.valueOf(2)));
        assertThat(ab.oneWayMinutes()).isGreaterThanOrEqualTo(1);
        assertThat(ab.roundTripMinutes()).isEqualTo(ab.oneWayMinutes() * 2);
        assertThat(ab).isEqualTo(ba);
    }

    @Test
    void shouldRejectInvalidCoordinates() {
        assertThatThrownBy(() -> provider.estimate(
                new BigDecimal("-91.0"), new BigDecimal("-46.5"),
                new BigDecimal("-23.6"), new BigDecimal("-46.5")
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> provider.estimate(
                new BigDecimal("-23.6"), new BigDecimal("181.0"),
                new BigDecimal("-23.6"), new BigDecimal("-46.5")
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
