package com.nuhmercado.api.pricing.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.dto.SplitOptimizationOptionResponse;
import com.nuhmercado.api.pricing.dto.StoreOptimizationOptionResponse;
import com.nuhmercado.api.shared.geo.HaversineDistanceProvider;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TwoStoreSplitOptimizerServiceTest {

    private TwoStoreSplitOptimizerService service;
    private Store storeA;
    private Store storeB;
    private UUID itemRiceId;
    private UUID itemCoffeeId;
    private BigDecimal originLat;
    private BigDecimal originLng;

    @BeforeEach
    void setUp() {
        service = new TwoStoreSplitOptimizerService(new HaversineDistanceProvider());

        originLat = new BigDecimal("-23.622900");
        originLng = new BigDecimal("-46.554800");

        storeA = new Store("Mercado A", "Rede A", null, "Rua A, 1", "São Caetano do Sul", "SP",
                new BigDecimal("-23.621000"), new BigDecimal("-46.554800"));
        ReflectionTestUtils.setField(storeA, "id", UUID.randomUUID());

        storeB = new Store("Mercado B", "Rede B", null, "Rua B, 2", "São Caetano do Sul", "SP",
                new BigDecimal("-23.619000"), new BigDecimal("-46.554800"));
        ReflectionTestUtils.setField(storeB, "id", UUID.randomUUID());

        itemRiceId = UUID.randomUUID();
        itemCoffeeId = UUID.randomUUID();
    }

    @Test
    void shouldRecommendSplitWhenNetSavingsMeetThreshold() {
        BasketItemEvaluation riceA = matchedItem(itemRiceId, "Arroz", "20.00");
        BasketItemEvaluation coffeeA = matchedItem(itemCoffeeId, "Café", "50.00");
        BasketItemEvaluation riceB = matchedItem(itemRiceId, "Arroz", "45.00");
        BasketItemEvaluation coffeeB = matchedItem(itemCoffeeId, "Café", "20.00");

        StoreBasketEvaluation evalA = new StoreBasketEvaluation(
                storeA, new BigDecimal("70.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceA, coffeeA)
        );
        StoreBasketEvaluation evalB = new StoreBasketEvaluation(
                storeB, new BigDecimal("65.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceB, coffeeB)
        );
        StoreOptimizationOptionResponse bestSingle = singleStoreOption(storeB, "65.00", "2.00", "67.00", 2);

        SplitOptimizationOptionResponse split = service.findBestSplit(
                List.of(evalA, evalB),
                bestSingle,
                originLat,
                originLng,
                new BigDecimal("1.50"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("20.00")
        );

        assertThat(split).isNotNull();
        assertThat(split.recommended()).isTrue();
        assertThat(split.itemsSubtotal()).isEqualByComparingTo("40.00");
        assertThat(split.totalRouteDistanceKm()).isGreaterThan(BigDecimal.ZERO);
        assertThat(split.coveragePercent()).isEqualByComparingTo("100.0");
        assertThat(split.stops()).hasSize(2);
        assertThat(split.stops().get(0).stopOrder()).isEqualTo(1);
        assertThat(split.stops().get(1).stopOrder()).isEqualTo(2);
        assertThat(split.stops()).allSatisfy(s -> {
            assertThat(s.itemsCount()).isEqualTo(1);
            assertThat(s.itemsSubtotal()).isEqualByComparingTo("20.00");
        });
        assertThat(split.savingsVsBestSingleStore()).isGreaterThanOrEqualTo(new BigDecimal("20.00"));
    }

    @Test
    void shouldNotRecommendSplitWhenSavingsAreBelowMinSplitSavings() {
        BasketItemEvaluation riceA = matchedItem(itemRiceId, "Arroz", "20.00");
        BasketItemEvaluation coffeeA = matchedItem(itemCoffeeId, "Café", "35.00");
        BasketItemEvaluation riceB = matchedItem(itemRiceId, "Arroz", "30.00");
        BasketItemEvaluation coffeeB = matchedItem(itemCoffeeId, "Café", "20.00");

        StoreBasketEvaluation evalA = new StoreBasketEvaluation(
                storeA, new BigDecimal("55.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceA, coffeeA)
        );
        StoreBasketEvaluation evalB = new StoreBasketEvaluation(
                storeB, new BigDecimal("50.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceB, coffeeB)
        );
        StoreOptimizationOptionResponse bestSingle = singleStoreOption(storeB, "50.00", "2.00", "52.00", 2);

        SplitOptimizationOptionResponse split = service.findBestSplit(
                List.of(evalA, evalB),
                bestSingle,
                originLat,
                originLng,
                new BigDecimal("1.50"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("20.00")
        );

        assertThat(split).isNotNull();
        assertThat(split.recommended()).isFalse();
        assertThat(split.savingsVsBestSingleStore()).isLessThan(new BigDecimal("20.00"));
    }

    @Test
    void shouldApplySecondStopPenaltyAndTimeCostToNetSavings() {
        BasketItemEvaluation riceA = matchedItem(itemRiceId, "Arroz", "20.00");
        BasketItemEvaluation coffeeA = matchedItem(itemCoffeeId, "Café", "50.00");
        BasketItemEvaluation riceB = matchedItem(itemRiceId, "Arroz", "45.00");
        BasketItemEvaluation coffeeB = matchedItem(itemCoffeeId, "Café", "20.00");

        StoreBasketEvaluation evalA = new StoreBasketEvaluation(
                storeA, new BigDecimal("70.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceA, coffeeA)
        );
        StoreBasketEvaluation evalB = new StoreBasketEvaluation(
                storeB, new BigDecimal("65.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceB, coffeeB)
        );
        StoreOptimizationOptionResponse bestSingle = singleStoreOption(storeB, "65.00", "0.00", "65.00", 2);

        SplitOptimizationOptionResponse split = service.findBestSplit(
                List.of(evalA, evalB),
                bestSingle,
                originLat,
                originLng,
                new BigDecimal("1.50"),
                new BigDecimal("0.50"),
                new BigDecimal("15.00"),
                new BigDecimal("10.00")
        );

        assertThat(split).isNotNull();
        assertThat(split.secondStopPenalty()).isEqualByComparingTo("15.00");
        assertThat(split.timeCost()).isGreaterThan(BigDecimal.ZERO);
        assertThat(split.recommended()).isFalse();
    }

    @Test
    void shouldPreferMatchedItemOverCheaperEstimatedMedian() {
        BasketItemEvaluation riceA = matchedItem(itemRiceId, "Arroz", "30.00");
        BasketItemEvaluation coffeeA = matchedItem(itemCoffeeId, "Café", "25.00");
        BasketItemEvaluation riceB = estimatedItem(itemRiceId, "Arroz", "10.00"); // estimado mais barato!
        BasketItemEvaluation coffeeB = matchedItem(itemCoffeeId, "Café", "15.00");

        StoreBasketEvaluation evalA = new StoreBasketEvaluation(
                storeA, new BigDecimal("55.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceA, coffeeA)
        );
        StoreBasketEvaluation evalB = new StoreBasketEvaluation(
                storeB, new BigDecimal("25.00"), 2, 1, 1, 0, new BigDecimal("50.0"), true, List.of(riceB, coffeeB)
        );
        StoreOptimizationOptionResponse bestSingle = singleStoreOption(storeA, "55.00", "0.00", "55.00", 2);

        SplitOptimizationOptionResponse split = service.findBestSplit(
                List.of(evalA, evalB),
                bestSingle,
                null,
                null,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO
        );

        assertThat(split).isNotNull();
        assertThat(split.matchedItemsCount()).isEqualTo(2);
        assertThat(split.estimatedItemsCount()).isEqualTo(0);
        assertThat(split.itemsSubtotal()).isEqualByComparingTo("45.00");
        assertThat(split.totalRouteDistanceKm()).isNull();
        assertThat(split.travelCost()).isEqualByComparingTo("0.00");
    }

    @Test
    void shouldReturnNullWhenOneStoreWinsAllItemsOrInputsInsufficient() {
        BasketItemEvaluation riceA = matchedItem(itemRiceId, "Arroz", "20.00");
        BasketItemEvaluation coffeeA = matchedItem(itemCoffeeId, "Café", "15.00");
        BasketItemEvaluation riceB = matchedItem(itemRiceId, "Arroz", "30.00");
        BasketItemEvaluation coffeeB = matchedItem(itemCoffeeId, "Café", "25.00");

        StoreBasketEvaluation evalA = new StoreBasketEvaluation(
                storeA, new BigDecimal("35.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceA, coffeeA)
        );
        StoreBasketEvaluation evalB = new StoreBasketEvaluation(
                storeB, new BigDecimal("55.00"), 2, 2, 0, 0, new BigDecimal("100.0"), true, List.of(riceB, coffeeB)
        );
        StoreOptimizationOptionResponse bestSingle = singleStoreOption(storeA, "35.00", "0.00", "35.00", 2);

        assertThat(service.findBestSplit(
                List.of(evalA, evalB), bestSingle, originLat, originLng, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        )).isNull();

        assertThat(service.findBestSplit(
                List.of(evalA), bestSingle, originLat, originLng, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        )).isNull();

        assertThat(service.findBestSplit(
                List.of(evalA, evalB), singleStoreOption(storeA, "20.00", "0.00", "20.00", 1),
                originLat, originLng, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        )).isNull();
    }

    private BasketItemEvaluation matchedItem(UUID id, String name, String price) {
        return new BasketItemEvaluation(
                id,
                UUID.randomUUID(),
                name,
                BigDecimal.ONE,
                "un",
                BaseUnit.UN,
                BigDecimal.ONE,
                PreferenceMode.CHEAPEST,
                BasketItemPricingStatus.MATCHED,
                false,
                new BigDecimal(price),
                new BigDecimal(price),
                UUID.randomUUID(),
                name + " Padrão",
                "Marca",
                new BigDecimal(price),
                false,
                Instant.now(),
                0L,
                PriceFreshness.HIGH
        );
    }

    private BasketItemEvaluation estimatedItem(UUID id, String name, String price) {
        return new BasketItemEvaluation(
                id,
                UUID.randomUUID(),
                name,
                BigDecimal.ONE,
                "un",
                BaseUnit.UN,
                BigDecimal.ONE,
                PreferenceMode.CHEAPEST,
                BasketItemPricingStatus.ESTIMATED,
                true,
                new BigDecimal(price),
                new BigDecimal(price),
                null,
                null,
                null,
                null,
                false,
                null,
                null,
                null
        );
    }

    private StoreOptimizationOptionResponse singleStoreOption(
            Store store, String subtotal, String travel, String effective, int totalPending
    ) {
        return new StoreOptimizationOptionResponse(
                store.getId(),
                store.getName(),
                store.getChainName(),
                store.getAddress(),
                store.getCity(),
                BigDecimal.ONE,
                new BigDecimal("2.00"),
                3,
                6,
                new BigDecimal(subtotal),
                new BigDecimal(travel),
                BigDecimal.ZERO,
                new BigDecimal(effective),
                totalPending,
                totalPending,
                0,
                0,
                new BigDecimal("100.0"),
                true,
                null,
                0L,
                List.of()
        );
    }
}
