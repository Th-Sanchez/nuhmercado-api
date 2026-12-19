package com.nuhmercado.api.pricing.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.service.UnitConversionService;
import com.nuhmercado.api.pricing.domain.BasketItemPricingStatus;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class BasketPricingServiceTest {

    private BasketPricingService service;
    private Instant now;
    private Store storeA;
    private Store storeB;
    private Store storeC;

    @BeforeEach
    void setUp() {
        service = new BasketPricingService(new UnitConversionService(), new PriceFreshnessClassifier());
        now = Instant.parse("2026-12-19T15:00:00Z");

        storeA = makeStore("Mercado A");
        storeB = makeStore("Mercado B");
        storeC = makeStore("Mercado C");
    }

    @Test
    void shouldRespectPreferenceModesAndPickLowestNormalizedPriceAcrossSizes() {
        CanonicalProduct rice = makeCanonical("Arroz", BaseUnit.KG);
        ProductVariant camil1kg = makeVariant(rice, "Camil", "Camil 1kg", "1", "kg", "1.0000");
        ProductVariant camil5kg = makeVariant(rice, "Camil", "Camil 5kg", "5", "kg", "5.0000");
        ProductVariant tioJoao5kg = makeVariant(rice, "Tio João", "Tio João 5kg", "5", "kg", "5.0000");
        ProductVariant unknownBrand = makeVariant(rice, "Genérico", "Genérico 5kg", "5", "kg", "5.0000");

        ShoppingList list = new ShoppingList(UUID.randomUUID(), "Teste");
        ShoppingListItem cheapestItem = makeItem(list, rice, "5", "kg", PreferenceMode.CHEAPEST, List.of(), null);
        ShoppingListItem brandsItem = makeItem(list, rice, "5", "kg", PreferenceMode.SPECIFIC_BRANDS, List.of("camil", "tio joão"), null);
        ShoppingListItem variantItem = makeItem(list, rice, "5", "kg", PreferenceMode.SPECIFIC_VARIANT, List.of(), camil5kg);

        List<PriceObservation> observations = List.of(
                makeObs(storeA, unknownBrand, "20.00", "4.0000", now.minus(Duration.ofDays(1))),
                makeObs(storeA, camil1kg, "8.00", "8.0000", now.minus(Duration.ofDays(1))),
                makeObs(storeA, camil5kg, "30.00", "6.0000", now.minus(Duration.ofDays(1))),
                makeObs(storeA, tioJoao5kg, "27.50", "5.5000", now.minus(Duration.ofDays(1)))
        );

        StoreBasketEvaluation eval = service.evaluateStores(
                List.of(storeA), List.of(cheapestItem, brandsItem, variantItem), observations, now
        ).get(0);

        assertThat(eval.eligible()).isTrue();
        assertThat(eval.matchedItemsCount()).isEqualTo(3);

        // CHEAPEST escolhe Genérico (4.00 * 5 = 20.00)
        assertThat(eval.items().get(0).matchedBrand()).isEqualTo("Genérico");
        assertThat(eval.items().get(0).calculatedPrice()).isEqualByComparingTo("20.00");

        // SPECIFIC_BRANDS ignora Genérico e escolhe Tio João (5.50 * 5 = 27.50)
        assertThat(eval.items().get(1).matchedBrand()).isEqualTo("Tio João");
        assertThat(eval.items().get(1).calculatedPrice()).isEqualByComparingTo("27.50");

        // SPECIFIC_VARIANT escolhe exatamente Camil 5kg (6.00 * 5 = 30.00)
        assertThat(eval.items().get(2).matchedVariantId()).isEqualTo(camil5kg.getId());
        assertThat(eval.items().get(2).calculatedPrice()).isEqualByComparingTo("30.00");

        assertThat(eval.itemsSubtotal()).isEqualByComparingTo("77.50");
    }

    @Test
    void shouldEstimateMissingItemsUsingRegionalMedianAndIgnoreExpiredPrices() {
        CanonicalProduct coffee = makeCanonical("Café", BaseUnit.KG);
        ProductVariant pilao500g = makeVariant(coffee, "Pilão", "Pilão 500g", "500", "g", "0.5000");
        CanonicalProduct oil = makeCanonical("Óleo", BaseUnit.L);
        CanonicalProduct unavailable = makeCanonical("Item Raro", BaseUnit.UN);

        ShoppingList list = new ShoppingList(UUID.randomUUID(), "Cesta");
        ShoppingListItem coffeeItem = makeItem(list, coffee, "500", "g", PreferenceMode.CHEAPEST, List.of(), null);
        ShoppingListItem oilItem = makeItem(list, oil, "1", "L", PreferenceMode.CHEAPEST, List.of(), null);
        ShoppingListItem rareItem = makeItem(list, unavailable, "1", "un", PreferenceMode.CHEAPEST, List.of(), null);

        // storeA = R$ 30/kg, storeB = R$ 50/kg (mediana par = R$ 40/kg -> 500g = R$ 20,00)
        // storeC tem preço expirado (50 dias) -> ignorado e recebe estimativa por mediana!
        List<PriceObservation> observations = List.of(
                makeObs(storeA, pilao500g, "15.00", "30.0000", now.minus(Duration.ofDays(2))),
                makeObs(storeB, pilao500g, "25.00", "50.0000", now.minus(Duration.ofDays(3))),
                makeObs(storeC, pilao500g, "5.00", "10.0000", now.minus(Duration.ofDays(50)))
        );

        List<StoreBasketEvaluation> evals = service.evaluateStores(
                List.of(storeA, storeB, storeC), List.of(coffeeItem, oilItem, rareItem), observations, now
        );

        // storeA: 1 matched / 3 total (33.3% < 50% -> ineligible)
        assertThat(evals.get(0).eligible()).isFalse();
        assertThat(evals.get(0).coveragePercent()).isEqualByComparingTo("33.3");
        assertThat(evals.get(0).unavailableItemsCount()).isEqualTo(2);
        assertThat(evals.get(0).items().get(2).status()).isEqualTo(BasketItemPricingStatus.UNAVAILABLE);

        // storeC: preço expirado ignorado -> recebe estimativa pela mediana R$ 40/kg * 0.5kg = R$ 20,00
        BasketItemEvaluation storeCCoffee = evals.get(2).items().get(0);
        assertThat(storeCCoffee.status()).isEqualTo(BasketItemPricingStatus.ESTIMATED);
        assertThat(storeCCoffee.estimated()).isTrue();
        assertThat(storeCCoffee.normalizedUnitPrice()).isEqualByComparingTo("40.0000");
        assertThat(storeCCoffee.calculatedPrice()).isEqualByComparingTo("20.00");
    }

    @Test
    void shouldApplyExactFiftyPercentCoverageThresholdAndOddMedian() {
        assertThat(service.calculateMedian(List.of(
                new BigDecimal("10"), new BigDecimal("50"), new BigDecimal("20")
        ))).isEqualByComparingTo("20.0000");

        CanonicalProduct milk = makeCanonical("Leite", BaseUnit.L);
        ProductVariant italac = makeVariant(milk, "Italac", "Italac 1L", "1", "L", "1.0000");
        CanonicalProduct sugar = makeCanonical("Açúcar", BaseUnit.KG);

        ShoppingList list = new ShoppingList(UUID.randomUUID(), "Dois Itens");
        ShoppingListItem item1 = makeItem(list, milk, "1", "L", PreferenceMode.CHEAPEST, List.of(), null);
        ShoppingListItem item2 = makeItem(list, sugar, "1", "kg", PreferenceMode.CHEAPEST, List.of(), null);

        List<PriceObservation> obs = List.of(makeObs(storeA, italac, "5.50", "5.5000", now));
        StoreBasketEvaluation eval = service.evaluateStores(List.of(storeA), List.of(item1, item2), obs, now).get(0);

        assertThat(eval.coveragePercent()).isEqualByComparingTo("50.0");
        assertThat(eval.eligible()).isTrue();
    }

    private Store makeStore(String name) {
        Store s = new Store(name, name, null, "Rua Teste, 1", "São Caetano do Sul", "SP", null, null);
        ReflectionTestUtils.setField(s, "id", UUID.randomUUID());
        return s;
    }

    private CanonicalProduct makeCanonical(String name, BaseUnit unit) {
        CanonicalProduct cp = new CanonicalProduct(name, "Mercearia", unit);
        ReflectionTestUtils.setField(cp, "id", UUID.randomUUID());
        return cp;
    }

    private ProductVariant makeVariant(
            CanonicalProduct cp, String brand, String name, String pkgQty, String pkgUnit, String baseQty
    ) {
        ProductVariant pv = new ProductVariant(
                cp, brand, name, new BigDecimal(pkgQty), pkgUnit, new BigDecimal(baseQty), null
        );
        ReflectionTestUtils.setField(pv, "id", UUID.randomUUID());
        return pv;
    }

    private ShoppingListItem makeItem(
            ShoppingList list,
            CanonicalProduct cp,
            String qty,
            String unit,
            PreferenceMode mode,
            List<String> brands,
            ProductVariant variant
    ) {
        ShoppingListItem item = new ShoppingListItem(
                list, cp, new BigDecimal(qty), unit, mode, brands, variant
        );
        ReflectionTestUtils.setField(item, "id", UUID.randomUUID());
        return item;
    }

    private PriceObservation makeObs(
            Store store, ProductVariant variant, String price, String normalized, Instant observedAt
    ) {
        PriceObservation po = new PriceObservation(
                store, variant, null, new BigDecimal(price), new BigDecimal(normalized), false, PriceSource.MANUAL, observedAt
        );
        ReflectionTestUtils.setField(po, "id", UUID.randomUUID());
        return po;
    }
}
