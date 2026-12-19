package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.service.UnitConversionService;
import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class BasketPricingService {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private final UnitConversionService unitConversionService;
    private final PriceFreshnessClassifier freshnessClassifier;

    public BasketPricingService(
            UnitConversionService unitConversionService,
            PriceFreshnessClassifier freshnessClassifier
    ) {
        this.unitConversionService = unitConversionService;
        this.freshnessClassifier = freshnessClassifier;
    }

    public List<StoreBasketEvaluation> evaluateStores(
            List<Store> candidateStores,
            List<ShoppingListItem> pendingItems,
            List<PriceObservation> observations,
            Instant referenceTime
    ) {
        if (candidateStores == null || candidateStores.isEmpty()) {
            return List.of();
        }

        Instant now = referenceTime != null ? referenceTime : Instant.now();
        List<ShoppingListItem> items = pendingItems != null ? pendingItems : List.of();

        // Agrupa observações válidas (não expiradas) por (storeId, canonicalProductId)
        Map<StoreCanonicalKey, List<PriceObservation>> groupedObservations = new HashMap<>();
        if (observations != null) {
            for (PriceObservation obs : observations) {
                if (!freshnessClassifier.isValidForRanking(obs.getObservedAt(), now)) {
                    continue;
                }
                UUID storeId = obs.getStore().getId();
                UUID canonicalId = obs.getProductVariant().getCanonicalProduct().getId();
                groupedObservations
                        .computeIfAbsent(new StoreCanonicalKey(storeId, canonicalId), k -> new ArrayList<>())
                        .add(obs);
            }
        }

        // Passo 1: resolve matches reais por mercado/item e coleta preços para mediana regional
        Map<UUID, Map<UUID, PriceObservation>> matchedByItemAndStore = new HashMap<>();
        Map<UUID, BigDecimal> desiredBaseByItem = new HashMap<>();
        Map<UUID, BigDecimal> medianNormalizedByItem = new HashMap<>();

        for (ShoppingListItem item : items) {
            BaseUnit baseUnit = item.getCanonicalProduct().getBaseUnit();
            String normalizedDesiredUnit = unitConversionService.normalizePackageUnit(item.getDesiredUnit());
            BigDecimal desiredBaseQuantity = unitConversionService.toBaseQuantity(
                    item.getDesiredQuantity(), normalizedDesiredUnit, baseUnit
            );
            desiredBaseByItem.put(item.getId(), desiredBaseQuantity);

            Map<UUID, PriceObservation> perStoreMatches = new HashMap<>();
            List<BigDecimal> regionalUnitPrices = new ArrayList<>();

            for (Store store : candidateStores) {
                List<PriceObservation> storeObs = groupedObservations.getOrDefault(
                        new StoreCanonicalKey(store.getId(), item.getCanonicalProduct().getId()),
                        List.of()
                );
                PriceObservation best = selectBestObservation(item, storeObs);
                if (best != null) {
                    perStoreMatches.put(store.getId(), best);
                    regionalUnitPrices.add(best.getNormalizedUnitPrice());
                }
            }

            matchedByItemAndStore.put(item.getId(), perStoreMatches);
            medianNormalizedByItem.put(item.getId(), calculateMedian(regionalUnitPrices));
        }

        // Passo 2: monta a avaliação completa de cada mercado
        int totalPending = items.size();
        List<StoreBasketEvaluation> results = new ArrayList<>(candidateStores.size());

        for (Store store : candidateStores) {
            BigDecimal subtotal = ZERO_MONEY;
            int matchedCount = 0;
            int estimatedCount = 0;
            int unavailableCount = 0;
            List<BasketItemEvaluation> itemEvaluations = new ArrayList<>(totalPending);

            for (ShoppingListItem item : items) {
                BigDecimal desiredBaseQty = desiredBaseByItem.get(item.getId());
                PriceObservation matched = matchedByItemAndStore.get(item.getId()).get(store.getId());

                if (matched != null) {
                    BigDecimal calculatedPrice = matched.getNormalizedUnitPrice()
                            .multiply(desiredBaseQty)
                            .setScale(2, RoundingMode.HALF_UP);
                    ProductVariant variant = matched.getProductVariant();
                    long ageInDays = freshnessClassifier.ageInDays(matched.getObservedAt(), now);
                    PriceFreshness freshness = freshnessClassifier.classify(matched.getObservedAt(), now);

                    subtotal = subtotal.add(calculatedPrice);
                    matchedCount++;

                    itemEvaluations.add(new BasketItemEvaluation(
                            item.getId(),
                            item.getCanonicalProduct().getId(),
                            item.getCanonicalProduct().getName(),
                            item.getDesiredQuantity(),
                            item.getDesiredUnit(),
                            item.getCanonicalProduct().getBaseUnit(),
                            desiredBaseQty,
                            item.getPreferenceMode(),
                            BasketItemPricingStatus.MATCHED,
                            false,
                            calculatedPrice,
                            matched.getNormalizedUnitPrice(),
                            variant.getId(),
                            variant.getVariantName(),
                            variant.getBrand(),
                            matched.getPrice(),
                            matched.isPromo(),
                            matched.getObservedAt(),
                            ageInDays,
                            freshness
                    ));
                } else {
                    BigDecimal median = medianNormalizedByItem.get(item.getId());
                    if (median != null) {
                        BigDecimal estimatedPrice = median
                                .multiply(desiredBaseQty)
                                .setScale(2, RoundingMode.HALF_UP);
                        subtotal = subtotal.add(estimatedPrice);
                        estimatedCount++;

                        itemEvaluations.add(new BasketItemEvaluation(
                                item.getId(),
                                item.getCanonicalProduct().getId(),
                                item.getCanonicalProduct().getName(),
                                item.getDesiredQuantity(),
                                item.getDesiredUnit(),
                                item.getCanonicalProduct().getBaseUnit(),
                                desiredBaseQty,
                                item.getPreferenceMode(),
                                BasketItemPricingStatus.ESTIMATED,
                                true,
                                estimatedPrice,
                                median,
                                null,
                                null,
                                null,
                                null,
                                false,
                                null,
                                null,
                                null
                        ));
                    } else {
                        unavailableCount++;
                        itemEvaluations.add(new BasketItemEvaluation(
                                item.getId(),
                                item.getCanonicalProduct().getId(),
                                item.getCanonicalProduct().getName(),
                                item.getDesiredQuantity(),
                                item.getDesiredUnit(),
                                item.getCanonicalProduct().getBaseUnit(),
                                desiredBaseQty,
                                item.getPreferenceMode(),
                                BasketItemPricingStatus.UNAVAILABLE,
                                false,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                false,
                                null,
                                null,
                                null
                        ));
                    }
                }
            }

            BigDecimal coveragePercent = totalPending == 0
                    ? BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf(matchedCount)
                            .multiply(HUNDRED)
                            .divide(BigDecimal.valueOf(totalPending), 1, RoundingMode.HALF_UP);
            boolean eligible = totalPending > 0 && (matchedCount * 2 >= totalPending);

            results.add(new StoreBasketEvaluation(
                    store,
                    subtotal.setScale(2, RoundingMode.HALF_UP),
                    totalPending,
                    matchedCount,
                    estimatedCount,
                    unavailableCount,
                    coveragePercent,
                    eligible,
                    itemEvaluations
            ));
        }

        return results;
    }

    private PriceObservation selectBestObservation(ShoppingListItem item, List<PriceObservation> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }

        PreferenceMode mode = item.getPreferenceMode();
        Set<String> allowedBrands = mode == PreferenceMode.SPECIFIC_BRANDS
                ? item.getPreferredBrands().stream()
                        .filter(Objects::nonNull)
                        .map(b -> b.trim().toLowerCase(Locale.ROOT))
                        .filter(b -> !b.isEmpty())
                        .collect(Collectors.toSet())
                : Set.of();
        UUID preferredVariantId = item.getPreferredVariant() != null ? item.getPreferredVariant().getId() : null;

        return candidates.stream()
                .filter(obs -> matchesPreference(mode, allowedBrands, preferredVariantId, obs.getProductVariant()))
                .min(Comparator.comparing(PriceObservation::getNormalizedUnitPrice)
                        .thenComparing(PriceObservation::getObservedAt, Comparator.reverseOrder()))
                .orElse(null);
    }

    private boolean matchesPreference(
            PreferenceMode mode,
            Set<String> allowedBrands,
            UUID preferredVariantId,
            ProductVariant variant
    ) {
        return switch (mode) {
            case CHEAPEST -> true;
            case SPECIFIC_BRANDS -> !allowedBrands.isEmpty()
                    && variant.getBrand() != null
                    && allowedBrands.contains(variant.getBrand().trim().toLowerCase(Locale.ROOT));
            case SPECIFIC_VARIANT -> preferredVariantId != null && preferredVariantId.equals(variant.getId());
        };
    }

    BigDecimal calculateMedian(List<BigDecimal> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        List<BigDecimal> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int size = sorted.size();
        int mid = size / 2;
        if (size % 2 == 1) {
            return sorted.get(mid).setScale(4, RoundingMode.HALF_UP);
        }
        return sorted.get(mid - 1)
                .add(sorted.get(mid))
                .divide(TWO, 4, RoundingMode.HALF_UP);
    }

    private record StoreCanonicalKey(UUID storeId, UUID canonicalProductId) {
    }
}
