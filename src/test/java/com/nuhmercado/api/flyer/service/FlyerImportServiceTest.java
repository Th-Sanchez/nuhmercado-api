package com.nuhmercado.api.flyer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import com.nuhmercado.api.catalog.domain.BaseUnit;
import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.flyer.domain.FlyerImport;
import com.nuhmercado.api.flyer.domain.FlyerImportStatus;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerItemRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerResponse;
import com.nuhmercado.api.flyer.dto.FlyerDetailResponse;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData.ExtractedFlyerItem;
import com.nuhmercado.api.flyer.port.FlyerVisionExtractor;
import com.nuhmercado.api.flyer.repository.FlyerImportItemRepository;
import com.nuhmercado.api.flyer.repository.FlyerImportRepository;
import com.nuhmercado.api.pricing.adapter.FlyerOcrAdapter;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.domain.PriceSource;
import com.nuhmercado.api.pricing.service.PriceObservationService;
import com.nuhmercado.api.receipt.service.StoreAliasResolutionService;
import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class FlyerImportServiceTest {

    @Mock
    private FlyerImportRepository flyerImportRepository;
    @Mock
    private FlyerImportItemRepository flyerImportItemRepository;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private ProductVariantRepository productVariantRepository;
    @Mock
    private FlyerVisionExtractor flyerVisionExtractor;
    @Mock
    private StoreAliasResolutionService storeAliasResolutionService;
    @Mock
    private PriceObservationService priceObservationService;

    private FlyerImportService service;
    private UUID userId;
    private Store store;
    private ProductVariant riceVariant;

    @BeforeEach
    void setUp() {
        service = new FlyerImportService(
                flyerImportRepository,
                flyerImportItemRepository,
                storeRepository,
                productVariantRepository,
                flyerVisionExtractor,
                storeAliasResolutionService,
                new FlyerOcrAdapter(),
                priceObservationService
        );
        userId = UUID.randomUUID();
        store = new Store("Coop Centro", "Coop", null, "Av. Goiás, 100", "São Caetano do Sul", "SP", null, null);
        ReflectionTestUtils.setField(store, "id", UUID.randomUUID());

        CanonicalProduct rice = new CanonicalProduct("Arroz Branco Tipo 1", "Mercearia", BaseUnit.KG);
        ReflectionTestUtils.setField(rice, "id", UUID.randomUUID());
        riceVariant = new ProductVariant(rice, "Camil", "Arroz Camil 5kg", new BigDecimal("5"), "kg", new BigDecimal("5.0000"), null);
        ReflectionTestUtils.setField(riceVariant, "id", UUID.randomUUID());
    }

    @Test
    void shouldScanFlyerAndSuggestVariantViaAlias() {
        MockMultipartFile image = new MockMultipartFile("image", "encarte.jpg", "image/jpeg", new byte[]{1, 2, 3});
        when(storeRepository.findById(store.getId())).thenReturn(Optional.of(store));
        when(flyerVisionExtractor.extract(any(), any())).thenReturn(new ExtractedFlyerData(
                LocalDate.now().plusDays(5),
                List.of(new ExtractedFlyerItem("ARROZ CAMIL 5KG", new BigDecimal("24.90")))
        ));
        when(flyerImportRepository.save(any(FlyerImport.class))).thenAnswer(inv -> {
            FlyerImport f = inv.getArgument(0);
            ReflectionTestUtils.setField(f, "id", UUID.randomUUID());
            return f;
        });
        when(storeAliasResolutionService.resolve(store.getId(), null, "ARROZ CAMIL 5KG"))
                .thenReturn(new StoreAliasResolutionService.AliasMatchResult(riceVariant, true, "EXACT_DESCRIPTION"));
        when(flyerImportItemRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        FlyerDetailResponse response = service.scanFlyer(userId, image, store.getId(), null);

        assertThat(response.status()).isEqualTo(FlyerImportStatus.PENDING_REVIEW);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).productVariantId()).isEqualTo(riceVariant.getId());
    }

    @Test
    void shouldConfirmFlyerBatchWithPromoTrueAndRejectReconfirmation() {
        UUID flyerId = UUID.randomUUID();
        FlyerImport flyer = new FlyerImport(userId, store, FlyerImportStatus.PENDING_REVIEW, LocalDate.now().plusDays(5));
        ReflectionTestUtils.setField(flyer, "id", flyerId);

        when(flyerImportRepository.findByIdAndUserId(flyerId, userId)).thenReturn(Optional.of(flyer));
        when(productVariantRepository.findById(riceVariant.getId())).thenReturn(Optional.of(riceVariant));
        when(flyerImportItemRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(flyerImportRepository.save(any(FlyerImport.class))).thenAnswer(inv -> inv.getArgument(0));
        when(priceObservationService.recordAll(anyList())).thenReturn(List.of(
                new PriceObservation(store, riceVariant, null, new BigDecimal("24.90"), new BigDecimal("4.9800"), true, PriceSource.FLYER_OCR, Instant.now())
        ));

        ConfirmFlyerRequest req = new ConfirmFlyerRequest(
                null,
                null,
                List.of(new ConfirmFlyerItemRequest("Arroz Camil 5kg", new BigDecimal("24.90"), riceVariant.getId()))
        );
        ConfirmFlyerResponse response = service.confirmFlyer(userId, flyerId, req);

        assertThat(response.flyer().status()).isEqualTo(FlyerImportStatus.CONFIRMED);
        assertThat(response.priceObservationsCreated()).isEqualTo(1);

        assertThatThrownBy(() -> service.confirmFlyer(userId, flyerId, req))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRejectConfirmWithoutAnyLinkedVariant() {
        UUID flyerId = UUID.randomUUID();
        FlyerImport flyer = new FlyerImport(userId, store, FlyerImportStatus.PENDING_REVIEW, null);
        ReflectionTestUtils.setField(flyer, "id", flyerId);

        when(flyerImportRepository.findByIdAndUserId(flyerId, userId)).thenReturn(Optional.of(flyer));

        ConfirmFlyerRequest req = new ConfirmFlyerRequest(
                null,
                null,
                List.of(new ConfirmFlyerItemRequest("Produto sem vínculo", new BigDecimal("9.99"), null))
        );

        assertThatThrownBy(() -> service.confirmFlyer(userId, flyerId, req))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
