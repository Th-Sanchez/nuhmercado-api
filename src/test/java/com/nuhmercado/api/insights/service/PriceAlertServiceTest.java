package com.nuhmercado.api.insights.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.insights.domain.PriceAlert;
import com.nuhmercado.api.insights.dto.CreatePriceAlertRequest;
import com.nuhmercado.api.insights.dto.PriceAlertResponse;
import com.nuhmercado.api.insights.repository.PriceAlertRepository;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.pricing.service.PriceFreshnessClassifier;
import com.nuhmercado.api.store.domain.Store;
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
class PriceAlertServiceTest {

    @Mock
    private PriceAlertRepository priceAlertRepository;
    @Mock
    private CanonicalProductRepository canonicalProductRepository;
    @Mock
    private ProductVariantRepository productVariantRepository;
    @Mock
    private PriceObservationRepository priceObservationRepository;

    private PriceAlertService service;
    private UUID userId;
    private CanonicalProduct rice;
    private CanonicalProduct coffee;
    private ProductVariant coffeeVar;
    private Store store;

    @BeforeEach
    void setUp() {
        service = new PriceAlertService(
                priceAlertRepository,
                canonicalProductRepository,
                productVariantRepository,
                priceObservationRepository,
                new PriceFreshnessClassifier()
        );
        userId = UUID.randomUUID();
        store = new Store("Sonda", "Sonda", null, "Rua X", "São Caetano do Sul", "SP", null, null);

        rice = new CanonicalProduct("Arroz", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(rice, "id", UUID.randomUUID());

        coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(coffee, "id", UUID.randomUUID());
        coffeeVar = new ProductVariant(coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), null);
        ReflectionTestUtils.setField(coffeeVar, "id", UUID.randomUUID());
    }

    @Test
    void shouldMarkAlertAsTriggeredWhenCurrentBestOfferMeetsTarget() {
        PriceAlert hitAlert = new PriceAlert(userId, coffee, coffeeVar, new BigDecimal("45.0000"));
        ReflectionTestUtils.setField(hitAlert, "id", UUID.randomUUID());

        UUID obsId = UUID.randomUUID();
        PriceObservation obs = new PriceObservation(
                store, coffeeVar, null, new BigDecimal("20.00"), new BigDecimal("40.0000"), true, PriceSource.FLYER_OCR, Instant.now()
        );

        when(priceAlertRepository.findAllWithDetailsByUserIdOrderByCreatedAtDesc(userId))
                .thenReturn(List.of(hitAlert));
        when(priceObservationRepository.findLatestObservationIdsByCanonicalProductId(any(UUID.class), any(Instant.class)))
                .thenReturn(List.of(obsId));
        when(priceObservationRepository.findAllWithDetailsByIdIn(anyCollection()))
                .thenReturn(List.of(obs));
        when(priceAlertRepository.save(any(PriceAlert.class))).thenAnswer(inv -> inv.getArgument(0));

        List<PriceAlertResponse> triggered = service.listAlerts(userId, true);

        assertThat(triggered).hasSize(1);
        assertThat(triggered.get(0).triggered()).isTrue();
        assertThat(triggered.get(0).currentBestNormalizedPrice()).isEqualByComparingTo("40.0000");
        assertThat(triggered.get(0).currentBestStoreName()).isEqualTo("Sonda");
    }

    @Test
    void shouldRejectVariantThatDoesNotBelongToCanonicalProduct() {
        when(canonicalProductRepository.findById(rice.getId())).thenReturn(Optional.of(rice));
        when(productVariantRepository.findById(coffeeVar.getId())).thenReturn(Optional.of(coffeeVar));

        CreatePriceAlertRequest req = new CreatePriceAlertRequest(
                rice.getId(), coffeeVar.getId(), new BigDecimal("5.00")
        );

        assertThatThrownBy(() -> service.createAlert(userId, req))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
