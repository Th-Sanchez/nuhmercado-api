package com.nuhmercado.api.insights.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.insights.dto.ReplenishmentSuggestionResponse;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReplenishmentServiceTest {

    @Mock
    private PriceObservationRepository priceObservationRepository;

    @Test
    void shouldCalculateCadenceDeduplicateReceiptsAndOrderDueNowFirst() {
        ReplenishmentService service = new ReplenishmentService(priceObservationRepository);
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T12:00:00Z");

        Store store = new Store("Coop", "Coop", null, "Av. Goiás", "São Caetano do Sul", "SP", null, null);
        CanonicalProduct coffee = new CanonicalProduct("Café", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(coffee, "id", UUID.randomUUID());
        ProductVariant coffeeVar = new ProductVariant(coffee, "Pilão", "Café Pilão 500g", new BigDecimal("500"), "g", new BigDecimal("0.5000"), null);

        CanonicalProduct milk = new CanonicalProduct("Leite", "Laticínios", BaseUnit.L);
        ReflectionTestUtils.setField(milk, "id", UUID.randomUUID());
        ProductVariant milkVar = new ProductVariant(milk, "Italac", "Leite Italac 1L", BigDecimal.ONE, "L", BigDecimal.ONE, null);

        CanonicalProduct salt = new CanonicalProduct("Sal", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(salt, "id", UUID.randomUUID());
        ProductVariant saltVar = new ProductVariant(salt, "Cisne", "Sal 1kg", BigDecimal.ONE, "kg", BigDecimal.ONE, null);

        UUID r1 = UUID.randomUUID();
        UUID r2 = UUID.randomUUID();
        UUID r3 = UUID.randomUUID();

        // Café: intervalo 15 dias, última compra há 16 dias -> dueNow=true
        PriceObservation c1 = new PriceObservation(store, coffeeVar, r1, new BigDecimal("20.00"), new BigDecimal("40.00"), false, PriceSource.RECEIPT_SCAN, now.minus(Duration.ofDays(31)));
        PriceObservation c2 = new PriceObservation(store, coffeeVar, r2, new BigDecimal("21.00"), new BigDecimal("42.00"), false, PriceSource.RECEIPT_SCAN, now.minus(Duration.ofDays(16)));
        // Duplicata no mesmo cupom r2 -> ignorada na contagem
        PriceObservation c2Dup = new PriceObservation(store, coffeeVar, r2, new BigDecimal("21.00"), new BigDecimal("42.00"), false, PriceSource.RECEIPT_SCAN, now.minus(Duration.ofDays(16)));

        // Leite: intervalo 10 dias, última compra há 2 dias -> dueNow=false
        PriceObservation m1 = new PriceObservation(store, milkVar, r1, new BigDecimal("5.00"), new BigDecimal("5.00"), false, PriceSource.RECEIPT_SCAN, now.minus(Duration.ofDays(12)));
        PriceObservation m2 = new PriceObservation(store, milkVar, r3, new BigDecimal("5.20"), new BigDecimal("5.20"), false, PriceSource.RECEIPT_SCAN, now.minus(Duration.ofDays(2)));

        // Sal: apenas 1 compra -> não deve aparecer
        PriceObservation s1 = new PriceObservation(store, saltVar, r1, new BigDecimal("3.00"), new BigDecimal("3.00"), false, PriceSource.RECEIPT_SCAN, now.minus(Duration.ofDays(20)));

        when(priceObservationRepository.findConfirmedObservationsByUserId(userId, ReceiptStatus.CONFIRMED))
                .thenReturn(List.of(c2, c2Dup, m2, c1, m1, s1));

        List<ReplenishmentSuggestionResponse> result = service.getSuggestions(userId, 10, now);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).canonicalProductName()).isEqualTo("Café");
        assertThat(result.get(0).purchaseCount()).isEqualTo(2);
        assertThat(result.get(0).averageIntervalDays()).isEqualTo(15);
        assertThat(result.get(0).daysSinceLastPurchase()).isEqualTo(16);
        assertThat(result.get(0).dueNow()).isTrue();

        assertThat(result.get(1).canonicalProductName()).isEqualTo("Leite");
        assertThat(result.get(1).averageIntervalDays()).isEqualTo(10);
        assertThat(result.get(1).dueNow()).isFalse();
    }
}
