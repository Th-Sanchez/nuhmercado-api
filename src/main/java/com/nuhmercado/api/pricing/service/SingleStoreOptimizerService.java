package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.dto.OptimizeListResponse;
import com.nuhmercado.api.pricing.dto.OptimizedItemBreakdownResponse;
import com.nuhmercado.api.pricing.dto.SplitOptimizationOptionResponse;
import com.nuhmercado.api.pricing.dto.StoreOptimizationOptionResponse;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.shared.geo.HaversineDistanceProvider;
import com.nuhmercado.api.shared.geo.RouteDistanceProvider;
import com.nuhmercado.api.shared.geo.RouteEstimate;
import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListItemRepository;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListRepository;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.dto.StoreRatingSummaryResponse;
import com.nuhmercado.api.store.repository.StoreRepository;
import com.nuhmercado.api.store.service.StoreReviewService;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SingleStoreOptimizerService {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal DEFAULT_MIN_SPLIT_SAVINGS = new BigDecimal("20.00");
    private static final BigDecimal MIN_ALLOWED_RATING = BigDecimal.ONE;
    private static final BigDecimal MAX_ALLOWED_RATING = BigDecimal.valueOf(5);

    private final ShoppingListRepository shoppingListRepository;
    private final ShoppingListItemRepository shoppingListItemRepository;
    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final PriceObservationRepository priceObservationRepository;
    private final PriceFreshnessClassifier freshnessClassifier;
    private final RouteDistanceProvider routeDistanceProvider;
    private final BasketPricingService basketPricingService;
    private final TwoStoreSplitOptimizerService twoStoreSplitOptimizerService;
    private final StoreReviewService storeReviewService;

    @Autowired
    public SingleStoreOptimizerService(
            ShoppingListRepository shoppingListRepository,
            ShoppingListItemRepository shoppingListItemRepository,
            UserRepository userRepository,
            StoreRepository storeRepository,
            PriceObservationRepository priceObservationRepository,
            PriceFreshnessClassifier freshnessClassifier,
            RouteDistanceProvider routeDistanceProvider,
            BasketPricingService basketPricingService,
            TwoStoreSplitOptimizerService twoStoreSplitOptimizerService,
            StoreReviewService storeReviewService
    ) {
        this.shoppingListRepository = shoppingListRepository;
        this.shoppingListItemRepository = shoppingListItemRepository;
        this.userRepository = userRepository;
        this.storeRepository = storeRepository;
        this.priceObservationRepository = priceObservationRepository;
        this.freshnessClassifier = freshnessClassifier;
        this.routeDistanceProvider = routeDistanceProvider;
        this.basketPricingService = basketPricingService;
        this.twoStoreSplitOptimizerService = twoStoreSplitOptimizerService;
        this.storeReviewService = storeReviewService;
    }

    public SingleStoreOptimizerService(
            ShoppingListRepository shoppingListRepository,
            ShoppingListItemRepository shoppingListItemRepository,
            UserRepository userRepository,
            StoreRepository storeRepository,
            PriceObservationRepository priceObservationRepository,
            PriceFreshnessClassifier freshnessClassifier,
            RouteDistanceProvider routeDistanceProvider,
            BasketPricingService basketPricingService
    ) {
        this(
                shoppingListRepository,
                shoppingListItemRepository,
                userRepository,
                storeRepository,
                priceObservationRepository,
                freshnessClassifier,
                routeDistanceProvider,
                basketPricingService,
                new TwoStoreSplitOptimizerService(routeDistanceProvider),
                null
        );
    }

    @Transactional(readOnly = true)
    public OptimizeListResponse optimizeSingleStore(
            UUID userId,
            UUID listId,
            BigDecimal lat,
            BigDecimal lng,
            BigDecimal maxRadiusKm,
            BigDecimal costPerKm,
            BigDecimal timePenaltyPerMin
    ) {
        return optimizeSingleStore(
                userId, listId, lat, lng, maxRadiusKm, costPerKm, timePenaltyPerMin, null, null, null
        );
    }

    @Transactional(readOnly = true)
    public OptimizeListResponse optimizeSingleStore(
            UUID userId,
            UUID listId,
            BigDecimal lat,
            BigDecimal lng,
            BigDecimal maxRadiusKm,
            BigDecimal costPerKm,
            BigDecimal timePenaltyPerMin,
            BigDecimal minSplitSavings,
            BigDecimal secondStopPenalty
    ) {
        return optimizeSingleStore(
                userId, listId, lat, lng, maxRadiusKm, costPerKm, timePenaltyPerMin, minSplitSavings, secondStopPenalty, null
        );
    }

    @Transactional(readOnly = true)
    public OptimizeListResponse optimizeSingleStore(
            UUID userId,
            UUID listId,
            BigDecimal lat,
            BigDecimal lng,
            BigDecimal maxRadiusKm,
            BigDecimal costPerKm,
            BigDecimal timePenaltyPerMin,
            BigDecimal minSplitSavings,
            BigDecimal secondStopPenalty,
            BigDecimal minRating
    ) {
        ShoppingList list = shoppingListRepository.findByIdAndUserId(listId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Lista de compras não encontrada."));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        if ((lat == null) != (lng == null)) {
            throw new IllegalArgumentException("Informe latitude e longitude juntas para otimizar por proximidade.");
        }
        if (lat != null) {
            HaversineDistanceProvider.validateCoordinates(lat, lng, "origem");
        }

        BigDecimal originLat = lat != null ? lat : user.getDefaultLatitude();
        BigDecimal originLng = lng != null ? lng : user.getDefaultLongitude();
        BigDecimal effectiveRadius = maxRadiusKm != null ? maxRadiusKm : user.getMaxRadiusKm();
        BigDecimal effectiveCostPerKm = costPerKm != null ? costPerKm : user.getCostPerKm();
        BigDecimal effectiveTimePenalty = timePenaltyPerMin != null ? timePenaltyPerMin : user.getTimePenaltyPerMin();
        BigDecimal effectiveMinSplitSavings = minSplitSavings != null
                ? minSplitSavings
                : (user.getMinSplitSavings() != null ? user.getMinSplitSavings() : DEFAULT_MIN_SPLIT_SAVINGS);
        BigDecimal effectiveSecondStopPenalty = secondStopPenalty != null ? secondStopPenalty : ZERO_MONEY;

        if (effectiveRadius == null || effectiveRadius.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Raio máximo de busca deve ser maior que zero.");
        }
        if (effectiveCostPerKm == null || effectiveCostPerKm.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Custo por km não pode ser negativo.");
        }
        if (effectiveTimePenalty == null || effectiveTimePenalty.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Penalidade por minuto não pode ser negativa.");
        }
        if (effectiveMinSplitSavings.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Economia mínima para dividir compra não pode ser negativa.");
        }
        if (effectiveSecondStopPenalty.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Penalidade por segunda parada não pode ser negativa.");
        }
        if (minRating != null && (minRating.compareTo(MIN_ALLOWED_RATING) < 0 || minRating.compareTo(MAX_ALLOWED_RATING) > 0)) {
            throw new IllegalArgumentException("Nota mínima deve estar entre 1.0 e 5.0.");
        }

        List<ShoppingListItem> pendingItems = shoppingListItemRepository
                .findAllWithDetailsByShoppingListIdAndStatus(listId, ShoppingListItemStatus.PENDING);

        if (pendingItems.isEmpty()) {
            return new OptimizeListResponse(
                    list.getId(),
                    list.getName(),
                    0,
                    originLat,
                    originLng,
                    effectiveRadius,
                    effectiveCostPerKm,
                    effectiveTimePenalty,
                    null,
                    null,
                    null,
                    List.of(),
                    List.of(),
                    effectiveMinSplitSavings,
                    minRating,
                    null
            );
        }

        List<Store> activeStores = storeRepository.search(null, null, true);
        Map<UUID, StoreRatingSummaryResponse> ratingSummaries = storeReviewService != null
                ? storeReviewService.getRatingSummariesByStoreIds(activeStores.stream().map(Store::getId).toList())
                : Map.of();
        boolean hasOrigin = originLat != null && originLng != null;
        Map<UUID, RouteEstimate> routeByStoreId = new HashMap<>();
        List<Store> candidateStores = new ArrayList<>();

        for (Store store : activeStores) {
            if (minRating != null) {
                StoreRatingSummaryResponse rating = ratingSummaries.get(store.getId());
                if (rating == null || rating.averageRating() == null || rating.averageRating().compareTo(minRating) < 0) {
                    continue;
                }
            }
            if (hasOrigin) {
                if (store.getLatitude() == null || store.getLongitude() == null) {
                    continue;
                }
                RouteEstimate estimate = routeDistanceProvider.estimate(
                        originLat, originLng, store.getLatitude(), store.getLongitude()
                );
                if (estimate.oneWayKm().compareTo(effectiveRadius) <= 0) {
                    routeByStoreId.put(store.getId(), estimate);
                    candidateStores.add(store);
                }
            } else {
                candidateStores.add(store);
            }
        }

        if (candidateStores.isEmpty()) {
            return new OptimizeListResponse(
                    list.getId(),
                    list.getName(),
                    pendingItems.size(),
                    originLat,
                    originLng,
                    effectiveRadius,
                    effectiveCostPerKm,
                    effectiveTimePenalty,
                    null,
                    null,
                    null,
                    List.of(),
                    List.of(),
                    effectiveMinSplitSavings,
                    minRating,
                    null
            );
        }

        Set<UUID> storeIds = candidateStores.stream().map(Store::getId).collect(Collectors.toSet());
        Set<UUID> canonicalIds = pendingItems.stream()
                .map(i -> i.getCanonicalProduct().getId())
                .collect(Collectors.toSet());
        Instant now = Instant.now();
        Instant cutoff = freshnessClassifier.validCutoff(now);

        List<UUID> observationIds = priceObservationRepository
                .findLatestObservationIdsByStoreIdsAndCanonicalProductIds(storeIds, canonicalIds, cutoff);
        List<PriceObservation> observations = observationIds.isEmpty()
                ? List.of()
                : priceObservationRepository.findAllWithDetailsByIdIn(observationIds);

        List<StoreBasketEvaluation> evaluations = basketPricingService.evaluateStores(
                candidateStores, pendingItems, observations, now
        );

        List<StoreOptimizationOptionResponse> eligibleStores = new ArrayList<>();
        List<StoreOptimizationOptionResponse> insufficientStores = new ArrayList<>();
        List<StoreBasketEvaluation> eligibleEvaluations = new ArrayList<>();

        for (StoreBasketEvaluation eval : evaluations) {
            Store store = eval.store();
            RouteEstimate route = routeByStoreId.get(store.getId());

            BigDecimal travelCost = ZERO_MONEY;
            BigDecimal timeCost = ZERO_MONEY;
            BigDecimal distanceKm = null;
            BigDecimal roundTripKm = null;
            Integer oneWayMinutes = null;
            Integer roundTripMinutes = null;

            if (route != null) {
                distanceKm = route.oneWayKm();
                roundTripKm = route.roundTripKm();
                oneWayMinutes = route.oneWayMinutes();
                roundTripMinutes = route.roundTripMinutes();
                travelCost = roundTripKm.multiply(effectiveCostPerKm).setScale(2, RoundingMode.HALF_UP);
                timeCost = BigDecimal.valueOf(roundTripMinutes)
                        .multiply(effectiveTimePenalty)
                        .setScale(2, RoundingMode.HALF_UP);
            }

            BigDecimal effectiveCost = eval.itemsSubtotal()
                    .add(travelCost)
                    .add(timeCost)
                    .setScale(2, RoundingMode.HALF_UP);

            List<OptimizedItemBreakdownResponse> breakdown = eval.items().stream()
                    .map(OptimizedItemBreakdownResponse::from)
                    .toList();

            StoreRatingSummaryResponse rating = ratingSummaries.get(store.getId());
            StoreOptimizationOptionResponse option = new StoreOptimizationOptionResponse(
                    store.getId(),
                    store.getName(),
                    store.getChainName(),
                    store.getAddress(),
                    store.getCity(),
                    distanceKm,
                    roundTripKm,
                    oneWayMinutes,
                    roundTripMinutes,
                    eval.itemsSubtotal(),
                    travelCost,
                    timeCost,
                    effectiveCost,
                    eval.totalPendingItems(),
                    eval.matchedItemsCount(),
                    eval.estimatedItemsCount(),
                    eval.unavailableItemsCount(),
                    eval.coveragePercent(),
                    eval.eligible(),
                    rating != null ? rating.averageRating() : null,
                    rating != null ? rating.ratingsCount() : 0L,
                    breakdown
            );

            if (eval.eligible()) {
                eligibleStores.add(option);
                eligibleEvaluations.add(eval);
            } else {
                insufficientStores.add(option);
            }
        }

        eligibleStores.sort(
                Comparator.comparing(StoreOptimizationOptionResponse::effectiveCost)
                        .thenComparing(StoreOptimizationOptionResponse::matchedItemsCount, Comparator.reverseOrder())
                        .thenComparing(
                                StoreOptimizationOptionResponse::distanceKm,
                                Comparator.nullsLast(Comparator.naturalOrder())
                        )
                        .thenComparing(StoreOptimizationOptionResponse::storeName, String.CASE_INSENSITIVE_ORDER)
        );

        insufficientStores.sort(
                Comparator.comparing(StoreOptimizationOptionResponse::matchedItemsCount, Comparator.reverseOrder())
                        .thenComparing(StoreOptimizationOptionResponse::effectiveCost)
                        .thenComparing(StoreOptimizationOptionResponse::storeName, String.CASE_INSENSITIVE_ORDER)
        );

        StoreOptimizationOptionResponse bestStore = eligibleStores.isEmpty() ? null : eligibleStores.get(0);
        BigDecimal savingsVsAverage = null;
        BigDecimal savingsVsWorst = null;

        if (eligibleStores.size() >= 2) {
            BigDecimal sum = eligibleStores.stream()
                    .map(StoreOptimizationOptionResponse::effectiveCost)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal average = sum.divide(BigDecimal.valueOf(eligibleStores.size()), 2, RoundingMode.HALF_UP);
            BigDecimal worst = eligibleStores.get(eligibleStores.size() - 1).effectiveCost();

            savingsVsAverage = average.subtract(bestStore.effectiveCost()).max(ZERO_MONEY).setScale(2, RoundingMode.HALF_UP);
            savingsVsWorst = worst.subtract(bestStore.effectiveCost()).max(ZERO_MONEY).setScale(2, RoundingMode.HALF_UP);
        }

        SplitOptimizationOptionResponse bestSplitOption = twoStoreSplitOptimizerService.findBestSplit(
                eligibleEvaluations,
                bestStore,
                originLat,
                originLng,
                effectiveCostPerKm,
                effectiveTimePenalty,
                effectiveSecondStopPenalty,
                effectiveMinSplitSavings,
                ratingSummaries
        );

        return new OptimizeListResponse(
                list.getId(),
                list.getName(),
                pendingItems.size(),
                originLat,
                originLng,
                effectiveRadius,
                effectiveCostPerKm,
                effectiveTimePenalty,
                savingsVsAverage,
                savingsVsWorst,
                bestStore,
                eligibleStores,
                insufficientStores,
                effectiveMinSplitSavings,
                minRating,
                bestSplitOption
        );
    }
}
