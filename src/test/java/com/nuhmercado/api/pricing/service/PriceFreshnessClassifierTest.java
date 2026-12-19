package com.nuhmercado.api.pricing.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.pricing.domain.PriceFreshness;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PriceFreshnessClassifierTest {

    private final PriceFreshnessClassifier classifier = new PriceFreshnessClassifier();
    private final Instant now = Instant.parse("2026-12-19T12:00:00Z");

    @Test
    void shouldClassifyFreshnessBoundariesCorrectly() {
        assertThat(classifier.classify(now, now)).isEqualTo(PriceFreshness.HIGH);
        assertThat(classifier.classify(now.minus(Duration.ofDays(7)), now)).isEqualTo(PriceFreshness.HIGH);
        assertThat(classifier.classify(now.minus(Duration.ofDays(8)), now)).isEqualTo(PriceFreshness.MEDIUM);
        assertThat(classifier.classify(now.minus(Duration.ofDays(21)), now)).isEqualTo(PriceFreshness.MEDIUM);
        assertThat(classifier.classify(now.minus(Duration.ofDays(22)), now)).isEqualTo(PriceFreshness.LOW);
        assertThat(classifier.classify(now.minus(Duration.ofDays(45)), now)).isEqualTo(PriceFreshness.LOW);
        assertThat(classifier.classify(now.minus(Duration.ofDays(46)), now)).isEqualTo(PriceFreshness.EXPIRED);
    }

    @Test
    void shouldClampFutureTimestampsToZeroDaysAndHighFreshness() {
        Instant future = now.plus(Duration.ofHours(6));
        assertThat(classifier.ageInDays(future, now)).isZero();
        assertThat(classifier.classify(future, now)).isEqualTo(PriceFreshness.HIGH);
        assertThat(classifier.isValidForRanking(future, now)).isTrue();
    }

    @Test
    void shouldInvalidateOnlyExpiredPricesForRanking() {
        assertThat(classifier.isValidForRanking(now.minus(Duration.ofDays(45)), now)).isTrue();
        assertThat(classifier.isValidForRanking(now.minus(Duration.ofDays(46)), now)).isFalse();
    }
}
