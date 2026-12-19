package com.nuhmercado.api.pricing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.pricing.adapter.JsonExternalPriceFeedAdapter;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportRequest;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportResponse;
import com.nuhmercado.api.pricing.dto.ExternalFeedOfferItemRequest;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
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
class ExternalPriceFeedServiceTest {

    @Mock
    private StoreRepository storeRepository;
    @Mock
    private ProductVariantRepository productVariantRepository;
    @Mock
    private PriceObservationService priceObservationService;

    private ExternalPriceFeedService service;
    private Store store;
    private ProductVariant riceVariant;
    private ProductVariant coffeeVariant;

    @BeforeEach
    void setUp() {
        service = new ExternalPriceFeedService(
                storeRepository,
                productVariantRepository,
                new JsonExternalPriceFeedAdapter(),
                priceObservationService,
                new PriceFreshnessClassifier()
        );

        store = new Store("Feed Store", "Rede Feed", null, "Av. Kennedy, 10", "São Caetano do Sul", "SP", null, null);
        ReflectionTestUtils.setField(store, "id", UUID.randomUUID());

        CanonicalProduct rice = new CanonicalProduct("Arroz", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(rice, "id", UUID.randomUUID());
        riceVariant = new ProductVariant(rice, "Camil", "Arroz Camil 5kg", new BigDecimal("5"), "kg", new BigDecimal("5.0000"), null);
        ReflectionTestUtils.setField(riceVariant, "id", UUID.randomUUID());

        CanonicalProduct coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(coffee, "id", UUID.randomUUID());
        coffeeVariant = new ProductVariant(coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), "7896005800010");
        ReflectionTestUtils.setField(coffeeVariant, "id", UUID.randomUUID());
    }

    @Test
    void shouldImportValidItemsByVariantIdAndEanAndSkipUnknown() {
        when(storeRepository.findById(store.getId())).thenReturn(Optional.of(store));
        when(productVariantRepository.findById(riceVariant.getId())).thenReturn(Optional.of(riceVariant));
        when(productVariantRepository.findWithCanonicalProductByEan("7896005800010"))
                .thenReturn(Optional.of(coffeeVariant));
        when(productVariantRepository.findWithCanonicalProductByEan("7890000000000"))
                .thenReturn(Optional.empty());

        Instant now = Instant.now();
        when(priceObservationService.recordAll(anyList())).thenReturn(List.of(
                new PriceObservation(store, riceVariant, null, new BigDecimal("25.90"), new BigDecimal("5.1800"), false, PriceSource.EXTERNAL_API, now),
                new PriceObservation(store, coffeeVariant, null, new BigDecimal("19.90"), new BigDecimal("39.8000"), true, PriceSource.EXTERNAL_API, now)
        ));

        ExternalFeedImportRequest req = new ExternalFeedImportRequest(
                "PARCEIRO_SCS_JSON",
                store.getId(),
                List.of(
                        new ExternalFeedOfferItemRequest(riceVariant.getId(), null, new BigDecimal("25.90"), false, now),
                        new ExternalFeedOfferItemRequest(null, "7896005800010", new BigDecimal("19.90"), true, now),
                        new ExternalFeedOfferItemRequest(null, "7890000000000", new BigDecimal("10.00"), false, now)
                )
        );

        ExternalFeedImportResponse res = service.importJsonFeed(req);

        assertThat(res.totalReceived()).isEqualTo(3);
        assertThat(res.importedCount()).isEqualTo(2);
        assertThat(res.skippedCount()).isEqualTo(1);
        assertThat(res.skippedReasons()).hasSize(1);
        assertThat(res.offers()).allMatch(o -> o.source() == PriceSource.EXTERNAL_API);
    }
}
