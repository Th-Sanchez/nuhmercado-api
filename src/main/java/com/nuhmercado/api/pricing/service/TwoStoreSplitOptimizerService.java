package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.dto.OptimizedItemBreakdownResponse;
import com.nuhmercado.api.pricing.dto.SplitOptimizationOptionResponse;
import com.nuhmercado.api.pricing.dto.SplitStoreStopResponse;
import com.nuhmercado.api.pricing.dto.StoreOptimizationOptionResponse;
import com.nuhmercado.api.shared.geo.RouteDistanceProvider;
import com.nuhmercado.api.shared.geo.RouteEstimate;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.dto.StoreRatingSummaryResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TwoStoreSplitOptimizerService {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final RouteDistanceProvider routeDistanceProvider;

    public TwoStoreSplitOptimizerService(RouteDistanceProvider routeDistanceProvider) {
        this.routeDistanceProvider = routeDistanceProvider;
    }

    public SplitOptimizationOptionResponse findBestSplit(
            List<StoreBasketEvaluation> eligibleEvaluations,
            StoreOptimizationOptionResponse bestSingleStore,
            BigDecimal originLat,
            BigDecimal originLng,
            BigDecimal costPerKm,
            BigDecimal timePenaltyPerMin,
            BigDecimal secondStopPenalty,
            BigDecimal minSplitSavings
    ) {
        return findBestSplit(
                eligibleEvaluations,
                bestSingleStore,
                originLat,
                originLng,
                costPerKm,
                timePenaltyPerMin,
                secondStopPenalty,
                minSplitSavings,
                Map.of()
        );
    }

    public SplitOptimizationOptionResponse findBestSplit(
            List<StoreBasketEvaluation> eligibleEvaluations,
            StoreOptimizationOptionResponse bestSingleStore,
            BigDecimal originLat,
            BigDecimal originLng,
            BigDecimal costPerKm,
            BigDecimal timePenaltyPerMin,
            BigDecimal secondStopPenalty,
            BigDecimal minSplitSavings,
            Map<UUID, StoreRatingSummaryResponse> ratingSummaries
    ) {
        if (eligibleEvaluations == null
                || eligibleEvaluations.size() < 2
                || bestSingleStore == null
                || bestSingleStore.totalPendingItems() < 2) {
            return null;
        }

        BigDecimal safeCostPerKm = costPerKm != null ? costPerKm : ZERO_MONEY;
        BigDecimal safeTimePenalty = timePenaltyPerMin != null ? timePenaltyPerMin : ZERO_MONEY;
        BigDecimal safeSecondStopPenalty = secondStopPenalty != null
                ? secondStopPenalty.setScale(2, RoundingMode.HALF_UP)
                : ZERO_MONEY;
        BigDecimal safeMinSplitSavings = minSplitSavings != null
                ? minSplitSavings.setScale(2, RoundingMode.HALF_UP)
                : ZERO_MONEY;

        boolean hasOrigin = originLat != null && originLng != null;
        int totalPending = bestSingleStore.totalPendingItems();

        Comparator<SplitOptimizationOptionResponse> bestComparator = Comparator
                .comparing(SplitOptimizationOptionResponse::effectiveCost)
                .thenComparing(SplitOptimizationOptionResponse::matchedItemsCount, Comparator.reverseOrder())
                .thenComparing(
                        SplitOptimizationOptionResponse::totalRouteDistanceKm,
                        Comparator.nullsLast(Comparator.naturalOrder())
                );

        SplitOptimizationOptionResponse best = null;

        for (int i = 0; i < eligibleEvaluations.size(); i++) {
            for (int j = i + 1; j < eligibleEvaluations.size(); j++) {
                StoreBasketEvaluation evalA = eligibleEvaluations.get(i);
                StoreBasketEvaluation evalB = eligibleEvaluations.get(j);

                List<BasketItemEvaluation> itemsA = new ArrayList<>();
                List<BasketItemEvaluation> itemsB = new ArrayList<>();

                int itemCount = Math.min(evalA.items().size(), evalB.items().size());
                for (int k = 0; k < itemCount; k++) {
                    BasketItemEvaluation itemA = evalA.items().get(k);
                    BasketItemEvaluation itemB = evalB.items().get(k);

                    if (shouldChooseA(itemA, itemB)) {
                        itemsA.add(itemA);
                    } else {
                        itemsB.add(itemB);
                    }
                }

                // Se todos os itens ficaram em um único mercado, não há divisão real.
                if (itemsA.isEmpty() || itemsB.isEmpty()) {
                    continue;
                }

                StopTotals totalsA = summarizeStop(itemsA);
                StopTotals totalsB = summarizeStop(itemsB);

                BigDecimal itemsSubtotal = totalsA.subtotal().add(totalsB.subtotal()).setScale(2, RoundingMode.HALF_UP);
                int matchedCount = totalsA.matched() + totalsB.matched();
                int estimatedCount = totalsA.estimated() + totalsB.estimated();
                int unavailableCount = totalsA.unavailable() + totalsB.unavailable();

                RouteChoice routeChoice = resolveBestRoute(
                        evalA.store(), evalB.store(),
                        totalsA.subtotal(), totalsB.subtotal(),
                        hasOrigin, originLat, originLng
                );

                BigDecimal travelCost = ZERO_MONEY;
                BigDecimal timeCost = ZERO_MONEY;
                if (routeChoice.totalDistanceKm() != null) {
                    travelCost = routeChoice.totalDistanceKm()
                            .multiply(safeCostPerKm)
                            .setScale(2, RoundingMode.HALF_UP);
                    timeCost = BigDecimal.valueOf(routeChoice.totalMinutes())
                            .multiply(safeTimePenalty)
                            .setScale(2, RoundingMode.HALF_UP);
                }

                BigDecimal effectiveCost = itemsSubtotal
                        .add(travelCost)
                        .add(timeCost)
                        .add(safeSecondStopPenalty)
                        .setScale(2, RoundingMode.HALF_UP);

                BigDecimal savingsVsSingle = bestSingleStore.effectiveCost()
                        .subtract(effectiveCost)
                        .setScale(2, RoundingMode.HALF_UP);

                boolean recommended = savingsVsSingle.compareTo(safeMinSplitSavings) >= 0
                        && savingsVsSingle.compareTo(BigDecimal.ZERO) > 0;

                BigDecimal coveragePercent = BigDecimal.valueOf(matchedCount)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(totalPending), 1, RoundingMode.HALF_UP);

                Map<UUID, StoreRatingSummaryResponse> safeRatings = ratingSummaries != null ? ratingSummaries : Map.of();
                List<SplitStoreStopResponse> stops = routeChoice.aFirst()
                        ? List.of(
                                toStopResponse(1, evalA.store(), itemsA, totalsA, safeRatings.get(evalA.store().getId())),
                                toStopResponse(2, evalB.store(), itemsB, totalsB, safeRatings.get(evalB.store().getId()))
                        )
                        : List.of(
                                toStopResponse(1, evalB.store(), itemsB, totalsB, safeRatings.get(evalB.store().getId())),
                                toStopResponse(2, evalA.store(), itemsA, totalsA, safeRatings.get(evalA.store().getId()))
                        );

                SplitOptimizationOptionResponse candidate = new SplitOptimizationOptionResponse(
                        stops,
                        routeChoice.totalDistanceKm(),
                        routeChoice.totalMinutes(),
                        itemsSubtotal,
                        travelCost,
                        timeCost,
                        safeSecondStopPenalty,
                        effectiveCost,
                        savingsVsSingle,
                        safeMinSplitSavings,
                        recommended,
                        totalPending,
                        matchedCount,
                        estimatedCount,
                        unavailableCount,
                        coveragePercent
                );

                if (best == null || bestComparator.compare(candidate, best) < 0) {
                    best = candidate;
                }
            }
        }

        return best;
    }

    private boolean shouldChooseA(BasketItemEvaluation a, BasketItemEvaluation b) {
        int rankA = statusPriority(a.status());
        int rankB = statusPriority(b.status());
        if (rankA != rankB) {
            return rankA > rankB;
        }
        if (a.calculatedPrice() != null && b.calculatedPrice() != null) {
            return a.calculatedPrice().compareTo(b.calculatedPrice()) <= 0;
        }
        if (a.calculatedPrice() != null) {
            return true;
        }
        return b.calculatedPrice() == null;
    }

    private int statusPriority(BasketItemPricingStatus status) {
        return switch (status) {
            case MATCHED -> 3;
            case ESTIMATED -> 2;
            case UNAVAILABLE -> 1;
        };
    }

    private RouteChoice resolveBestRoute(
            Store storeA,
            Store storeB,
            BigDecimal subtotalA,
            BigDecimal subtotalB,
            boolean hasOrigin,
            BigDecimal originLat,
            BigDecimal originLng
    ) {
        boolean storesHaveCoords = storeA.getLatitude() != null && storeA.getLongitude() != null
                && storeB.getLatitude() != null && storeB.getLongitude() != null;

        if (!hasOrigin || !storesHaveCoords) {
            boolean aFirst = subtotalA.compareTo(subtotalB) >= 0;
            return new RouteChoice(aFirst, null, null);
        }

        RouteEstimate originToA = routeDistanceProvider.estimate(
                originLat, originLng, storeA.getLatitude(), storeA.getLongitude()
        );
        RouteEstimate originToB = routeDistanceProvider.estimate(
                originLat, originLng, storeB.getLatitude(), storeB.getLongitude()
        );
        RouteEstimate aToB = routeDistanceProvider.estimate(
                storeA.getLatitude(), storeA.getLongitude(), storeB.getLatitude(), storeB.getLongitude()
        );
        RouteEstimate bToA = routeDistanceProvider.estimate(
                storeB.getLatitude(), storeB.getLongitude(), storeA.getLatitude(), storeA.getLongitude()
        );
        RouteEstimate aToOrigin = routeDistanceProvider.estimate(
                storeA.getLatitude(), storeA.getLongitude(), originLat, originLng
        );
        RouteEstimate bToOrigin = routeDistanceProvider.estimate(
                storeB.getLatitude(), storeB.getLongitude(), originLat, originLng
        );

        BigDecimal kmAB = originToA.oneWayKm()
                .add(aToB.oneWayKm())
                .add(bToOrigin.oneWayKm())
                .setScale(2, RoundingMode.HALF_UP);
        int minAB = originToA.oneWayMinutes() + aToB.oneWayMinutes() + bToOrigin.oneWayMinutes();

        BigDecimal kmBA = originToB.oneWayKm()
                .add(bToA.oneWayKm())
                .add(aToOrigin.oneWayKm())
                .setScale(2, RoundingMode.HALF_UP);
        int minBA = originToB.oneWayMinutes() + bToA.oneWayMinutes() + aToOrigin.oneWayMinutes();

        int kmCmp = kmAB.compareTo(kmBA);
        if (kmCmp < 0) {
            return new RouteChoice(true, kmAB, minAB);
        }
        if (kmCmp > 0) {
            return new RouteChoice(false, kmBA, minBA);
        }
        if (minAB < minBA) {
            return new RouteChoice(true, kmAB, minAB);
        }
        if (minBA < minAB) {
            return new RouteChoice(false, kmBA, minBA);
        }
        boolean aCloserToOrigin = originToA.oneWayKm().compareTo(originToB.oneWayKm()) <= 0;
        return new RouteChoice(aCloserToOrigin, kmAB, minAB);
    }

    private StopTotals summarizeStop(List<BasketItemEvaluation> items) {
        BigDecimal subtotal = ZERO_MONEY;
        int matched = 0;
        int estimated = 0;
        int unavailable = 0;

        for (BasketItemEvaluation item : items) {
            if (item.calculatedPrice() != null) {
                subtotal = subtotal.add(item.calculatedPrice());
            }
            switch (item.status()) {
                case MATCHED -> matched++;
                case ESTIMATED -> estimated++;
                case UNAVAILABLE -> unavailable++;
            }
        }
        return new StopTotals(subtotal.setScale(2, RoundingMode.HALF_UP), matched, estimated, unavailable);
    }

    private SplitStoreStopResponse toStopResponse(
            int stopOrder,
            Store store,
            List<BasketItemEvaluation> items,
            StopTotals totals,
            StoreRatingSummaryResponse rating
    ) {
        List<OptimizedItemBreakdownResponse> breakdown = items.stream()
                .map(OptimizedItemBreakdownResponse::from)
                .toList();
        return new SplitStoreStopResponse(
                stopOrder,
                store.getId(),
                store.getName(),
                store.getChainName(),
                store.getAddress(),
                store.getCity(),
                items.size(),
                totals.matched(),
                totals.estimated(),
                totals.unavailable(),
                totals.subtotal(),
                rating != null ? rating.averageRating() : null,
                rating != null ? rating.ratingsCount() : 0L,
                breakdown
        );
    }

    private record StopTotals(BigDecimal subtotal, int matched, int estimated, int unavailable) {
    }

    private record RouteChoice(boolean aFirst, BigDecimal totalDistanceKm, Integer totalMinutes) {
    }
}
