package com.nuhmercado.api.insights.service;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.insights.dto.ReplenishmentSuggestionResponse;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReplenishmentService {

    private static final int MAX_LIMIT = 50;

    private final PriceObservationRepository priceObservationRepository;

    public ReplenishmentService(PriceObservationRepository priceObservationRepository) {
        this.priceObservationRepository = priceObservationRepository;
    }

    @Transactional(readOnly = true)
    public List<ReplenishmentSuggestionResponse> getSuggestions(UUID userId, int limit) {
        return getSuggestions(userId, limit, Instant.now());
    }

    List<ReplenishmentSuggestionResponse> getSuggestions(UUID userId, int limit, Instant referenceTime) {
        int safeLimit = limit <= 0 ? 10 : Math.min(limit, MAX_LIMIT);
        List<PriceObservation> observations = priceObservationRepository
                .findConfirmedObservationsByUserId(userId, ReceiptStatus.CONFIRMED);

        if (observations.isEmpty()) {
            return List.of();
        }

        // Agrupa por produto canônico mantendo ordem decrescente de observedAt
        Map<UUID, List<PriceObservation>> byCanonical = new LinkedHashMap<>();
        for (PriceObservation obs : observations) {
            UUID canonicalId = obs.getProductVariant().getCanonicalProduct().getId();
            byCanonical.computeIfAbsent(canonicalId, k -> new ArrayList<>()).add(obs);
        }

        Instant now = referenceTime != null ? referenceTime : Instant.now();
        List<ReplenishmentSuggestionResponse> suggestions = new ArrayList<>();

        for (List<PriceObservation> group : byCanonical.values()) {
            // Deduplica compras do mesmo cupom fiscal (receiptId)
            Map<String, PriceObservation> distinctPurchases = new LinkedHashMap<>();
            for (PriceObservation obs : group) {
                String purchaseKey = obs.getReceiptId() != null
                        ? obs.getReceiptId().toString()
                        : obs.getObservedAt().toString();
                distinctPurchases.putIfAbsent(purchaseKey, obs);
            }

            if (distinctPurchases.size() < 2) {
                continue;
            }

            List<PriceObservation> sorted = new ArrayList<>(distinctPurchases.values());
            sorted.sort(Comparator.comparing(PriceObservation::getObservedAt));

            long totalDaysBetween = 0L;
            for (int i = 1; i < sorted.size(); i++) {
                long days = Math.max(0L, Duration.between(
                        sorted.get(i - 1).getObservedAt(),
                        sorted.get(i).getObservedAt()
                ).toDays());
                totalDaysBetween += days;
            }
            int intervals = sorted.size() - 1;
            long averageIntervalDays = Math.max(1L, Math.round((double) totalDaysBetween / intervals));

            PriceObservation latest = sorted.get(sorted.size() - 1);
            long daysSinceLast = Math.max(0L, Duration.between(latest.getObservedAt(), now).toDays());
            long daysUntilDue = averageIntervalDays - daysSinceLast;
            long dueThreshold = Math.max(1L, Math.round(averageIntervalDays * 0.85));
            boolean dueNow = daysSinceLast >= dueThreshold;

            ProductVariant latestVariant = latest.getProductVariant();
            CanonicalProduct canonical = latestVariant.getCanonicalProduct();

            suggestions.add(new ReplenishmentSuggestionResponse(
                    canonical.getId(),
                    canonical.getName(),
                    canonical.getBaseUnit(),
                    latestVariant.getPackageQuantity(),
                    latestVariant.getPackageUnit(),
                    sorted.size(),
                    averageIntervalDays,
                    daysSinceLast,
                    daysUntilDue,
                    dueNow,
                    latest.getObservedAt(),
                    latest.getStore().getName(),
                    latestVariant.getVariantName()
            ));
        }

        suggestions.sort(
                Comparator.comparing(ReplenishmentSuggestionResponse::dueNow, Comparator.reverseOrder())
                        .thenComparingLong(ReplenishmentSuggestionResponse::daysUntilDue)
                        .thenComparing(ReplenishmentSuggestionResponse::canonicalProductName, String.CASE_INSENSITIVE_ORDER)
        );

        return suggestions.size() <= safeLimit ? suggestions : suggestions.subList(0, safeLimit);
    }
}
