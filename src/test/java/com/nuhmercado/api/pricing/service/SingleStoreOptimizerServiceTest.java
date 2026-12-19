package com.nuhmercado.api.pricing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.service.UnitConversionService;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.dto.OptimizeListResponse;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.shared.geo.HaversineDistanceProvider;
import com.nuhmercado.api.shoppinglist.domain.PreferenceMode;
import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListItemRepository;
import com.nuhmercado.api.shoppinglist.repository.ShoppingListRepository;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SingleStoreOptimizerServiceTest {

    @Mock
    private ShoppingListRepository shoppingListRepository;
    @Mock
    private ShoppingListItemRepository shoppingListItemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private PriceObservationRepository priceObservationRepository;

    private SingleStoreOptimizerService optimizerService;
    private UUID userId;
    private UUID listId;
    private User user;
    private ShoppingList list;
    private ShoppingListItem milkItem;
    private ProductVariant milkVariant;
    private Store nearStore;
    private Store farCheaperStore;

    @BeforeEach
    void setUp() {
        optimizerService = new SingleStoreOptimizerService(
                shoppingListRepository,
                shoppingListItemRepository,
                userRepository,
                storeRepository,
                priceObservationRepository,
                new PriceFreshnessClassifier(),
                new HaversineDistanceProvider(),
                new BasketPricingService(new UnitConversionService(), new PriceFreshnessClassifier())
        );

        userId = UUID.randomUUID();
        listId = UUID.randomUUID();
        user = new User("Família", "fam@nuhmercado.local", "hash");
        ReflectionTestUtils.setField(user, "id", userId);
        user.setMaxRadiusKm(new BigDecimal("10.00"));
        user.setCostPerKm(new BigDecimal("1.50"));
        user.setTimePenaltyPerMin(new BigDecimal("0.00"));

        list = new ShoppingList(userId, "Compras");
        ReflectionTestUtils.setField(list, "id", listId);

        CanonicalProduct milk = new CanonicalProduct("Leite", "Laticínios", BaseUnit.L);
        ReflectionTestUtils.setField(milk, "id", UUID.randomUUID());
        milkVariant = new ProductVariant(milk, "Italac", "Italac 1L", BigDecimal.ONE, "L", new BigDecimal("1.0000"), null);
        ReflectionTestUtils.setField(milkVariant, "id", UUID.randomUUID());

        milkItem = new ShoppingListItem(list, milk, new BigDecimal("10"), "L", PreferenceMode.CHEAPEST, List.of(), null);
        ReflectionTestUtils.setField(milkItem, "id", UUID.randomUUID());

        nearStore = new Store("Mercado Perto", null, null, "Rua 1", "São Caetano do Sul", "SP",
                new BigDecimal("-23.623000"), new BigDecimal("-46.554800"));
        ReflectionTestUtils.setField(nearStore, "id", UUID.randomUUID());

        farCheaperStore = new Store("Mercado Barato Longe", null, null, "Rua 2", "São Caetano do Sul", "SP",
                new BigDecimal("-23.600000"), new BigDecimal("-46.554800"));
        ReflectionTestUtils.setField(farCheaperStore, "id", UUID.randomUUID());
    }

    @Test
    void shouldFlipWinnerWhenTravelAndTimeCostsIncrease() {
        UUID obsNearId = UUID.randomUUID();
        UUID obsFarId = UUID.randomUUID();
        PriceObservation obsNear = new PriceObservation(
                nearStore, milkVariant, null, new BigDecimal("6.00"), new BigDecimal("6.0000"), false, PriceSource.MANUAL, Instant.now()
        );
        PriceObservation obsFar = new PriceObservation(
                farCheaperStore, milkVariant, null, new BigDecimal("5.00"), new BigDecimal("5.0000"), false, PriceSource.MANUAL, Instant.now()
        );
        ReflectionTestUtils.setField(obsNear, "id", obsNearId);
        ReflectionTestUtils.setField(obsFar, "id", obsFarId);

        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(shoppingListItemRepository.findAllWithDetailsByShoppingListIdAndStatus(listId, ShoppingListItemStatus.PENDING))
                .thenReturn(List.of(milkItem));
        when(storeRepository.search(null, null, true)).thenReturn(List.of(nearStore, farCheaperStore));
        when(priceObservationRepository.findLatestObservationIdsByStoreIdsAndCanonicalProductIds(
                anyCollection(), anyCollection(), any(Instant.class)
        )).thenReturn(List.of(obsNearId, obsFarId));
        when(priceObservationRepository.findAllWithDetailsByIdIn(List.of(obsNearId, obsFarId)))
                .thenReturn(List.of(obsNear, obsFar));

        // Com costPerKm = 0 e timePenalty = 0 -> vence Mercado Barato Longe (R$ 50 vs R$ 60)
        OptimizeListResponse cheapTravel = optimizerService.optimizeSingleStore(
                userId, listId,
                new BigDecimal("-23.622900"), new BigDecimal("-46.554800"),
                new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO
        );
        assertThat(cheapTravel.bestStore().storeId()).isEqualTo(farCheaperStore.getId());
        assertThat(cheapTravel.savingsVsWorst()).isEqualByComparingTo("10.00");
        assertThat(cheapTravel.savingsVsAverage()).isEqualByComparingTo("5.00");

        // Com costPerKm = 4.00 -> custo de ida/volta (~6.4 km) faz Mercado Perto vencer!
        OptimizeListResponse highTravel = optimizerService.optimizeSingleStore(
                userId, listId,
                new BigDecimal("-23.622900"), new BigDecimal("-46.554800"),
                new BigDecimal("10.00"), new BigDecimal("4.00"), new BigDecimal("1.00")
        );
        assertThat(highTravel.bestStore().storeId()).isEqualTo(nearStore.getId());
        assertThat(highTravel.bestStore().travelCost()).isLessThan(highTravel.eligibleStores().get(1).travelCost());
        assertThat(highTravel.bestStore().timeCost()).isLessThan(highTravel.eligibleStores().get(1).timeCost());
    }

    @Test
    void shouldOptimizeWithZeroTravelCostWhenUserHasNoOriginCoordinates() {
        UUID obsNearId = UUID.randomUUID();
        PriceObservation obsNear = new PriceObservation(
                nearStore, milkVariant, null, new BigDecimal("6.00"), new BigDecimal("6.0000"), false, PriceSource.MANUAL, Instant.now()
        );
        ReflectionTestUtils.setField(obsNear, "id", obsNearId);

        when(shoppingListRepository.findByIdAndUserId(listId, userId)).thenReturn(Optional.of(list));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(shoppingListItemRepository.findAllWithDetailsByShoppingListIdAndStatus(listId, ShoppingListItemStatus.PENDING))
                .thenReturn(List.of(milkItem));
        when(storeRepository.search(null, null, true)).thenReturn(List.of(nearStore));
        when(priceObservationRepository.findLatestObservationIdsByStoreIdsAndCanonicalProductIds(
                anyCollection(), anyCollection(), any(Instant.class)
        )).thenReturn(List.of(obsNearId));
        when(priceObservationRepository.findAllWithDetailsByIdIn(List.of(obsNearId)))
                .thenReturn(List.of(obsNear));

        OptimizeListResponse response = optimizerService.optimizeSingleStore(
                userId, listId, null, null, null, null, null
        );
        assertThat(response.bestStore().travelCost()).isEqualByComparingTo("0.00");
        assertThat(response.bestStore().timeCost()).isEqualByComparingTo("0.00");
        assertThat(response.bestStore().distanceKm()).isNull();
        assertThat(response.bestStore().effectiveCost()).isEqualByComparingTo("60.00");
    }
}
