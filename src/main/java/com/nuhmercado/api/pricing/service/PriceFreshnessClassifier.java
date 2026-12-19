package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.pricing.domain.PriceFreshness;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class PriceFreshnessClassifier {

    public static final int HIGH_MAX_DAYS = 7;
    public static final int MEDIUM_MAX_DAYS = 21;
    public static final int MAX_VALID_AGE_DAYS = 45;

    public long ageInDays(Instant observedAt, Instant referenceTime) {
        if (observedAt == null || referenceTime == null) {
            return Long.MAX_VALUE;
        }
        Duration elapsed = Duration.between(observedAt, referenceTime);
        if (elapsed.isNegative()) {
            return 0L;
        }
        return elapsed.toDays();
    }

    public PriceFreshness classify(Instant observedAt, Instant referenceTime) {
        long days = ageInDays(observedAt, referenceTime);
        if (days <= HIGH_MAX_DAYS) {
            return PriceFreshness.HIGH;
        }
        if (days <= MEDIUM_MAX_DAYS) {
            return PriceFreshness.MEDIUM;
        }
        if (days <= MAX_VALID_AGE_DAYS) {
            return PriceFreshness.LOW;
        }
        return PriceFreshness.EXPIRED;
    }

    public boolean isValidForRanking(Instant observedAt, Instant referenceTime) {
        return classify(observedAt, referenceTime) != PriceFreshness.EXPIRED;
    }

    public Instant validCutoff(Instant referenceTime) {
        return referenceTime.minus(Duration.ofDays(MAX_VALID_AGE_DAYS));
    }
}
