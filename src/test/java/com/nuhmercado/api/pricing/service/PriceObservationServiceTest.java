package com.nuhmercado.api.pricing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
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
class PriceObservationServiceTest {

    @Mock
    private PriceObservationRepository priceObservationRepository;

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    private PriceObservationService service;

    @BeforeEach
    void setUp() {
        service = new PriceObservationService(priceObservationRepository, storeRepository, productVariantRepository);
    }

    @Test
    void shouldCalculateNormalizedUnitPriceAndPersistObservations() {
        Store store = new Store("Coop", "Coop", null, "Av. Goiás", "São Caetano do Sul", "SP", null, null);
        UUID storeId = UUID.randomUUID();
        ReflectionTestUtils.setField(store, "id", storeId);

        CanonicalProduct coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        ProductVariant pilao500g = new ProductVariant(
                coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), null
        );
        UUID variantId = UUID.randomUUID();
        ReflectionTestUtils.setField(pilao500g, "id", variantId);

        when(storeRepository.findById(storeId)).thenReturn(Optional.of(store));
        when(productVariantRepository.findById(variantId)).thenReturn(Optional.of(pilao500g));
        when(priceObservationRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        NormalizedPriceInput input = new NormalizedPriceInput(
                storeId, variantId, UUID.randomUUID(), new BigDecimal("18.50"), true,
                PriceSource.RECEIPT_SCAN, Instant.now()
        );

        List<PriceObservation> saved = service.recordAll(List.of(input));

        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getPrice()).isEqualByComparingTo("18.50");
        assertThat(saved.get(0).getNormalizedUnitPrice()).isEqualByComparingTo("37.0000");
        assertThat(saved.get(0).isPromo()).isTrue();
    }

    @Test
    void shouldRejectNonPositivePrice() {
        NormalizedPriceInput input = new NormalizedPriceInput(
                UUID.randomUUID(), UUID.randomUUID(), null, BigDecimal.ZERO, false,
                PriceSource.MANUAL, Instant.now()
        );

        assertThatThrownBy(() -> service.recordAll(List.of(input)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
