package com.nuhmercado.api.flyer.service;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.flyer.domain.FlyerImport;
import com.nuhmercado.api.flyer.domain.FlyerImportItem;
import com.nuhmercado.api.flyer.domain.FlyerImportStatus;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerItemRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerRequest;
import com.nuhmercado.api.flyer.dto.ConfirmFlyerResponse;
import com.nuhmercado.api.flyer.dto.FlyerDetailResponse;
import com.nuhmercado.api.flyer.dto.FlyerItemResponse;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData.ExtractedFlyerItem;
import com.nuhmercado.api.flyer.port.FlyerVisionExtractor;
import com.nuhmercado.api.flyer.repository.FlyerImportItemRepository;
import com.nuhmercado.api.flyer.repository.FlyerImportRepository;
import com.nuhmercado.api.pricing.adapter.FlyerOcrAdapter;
import com.nuhmercado.api.pricing.adapter.FlyerOcrAdapter.FlyerBatchPayload;
import com.nuhmercado.api.pricing.adapter.FlyerOcrAdapter.FlyerOfferEntry;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.service.PriceObservationService;
import com.nuhmercado.api.receipt.service.StoreAliasResolutionService;
import com.nuhmercado.api.shared.error.ConflictException;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.io.IOException;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FlyerImportService {

    private static final long MAX_IMAGE_BYTES = 10L * 1024L * 1024L;

    private final FlyerImportRepository flyerImportRepository;
    private final FlyerImportItemRepository flyerImportItemRepository;
    private final StoreRepository storeRepository;
    private final ProductVariantRepository productVariantRepository;
    private final FlyerVisionExtractor flyerVisionExtractor;
    private final StoreAliasResolutionService storeAliasResolutionService;
    private final FlyerOcrAdapter flyerOcrAdapter;
    private final PriceObservationService priceObservationService;

    public FlyerImportService(
            FlyerImportRepository flyerImportRepository,
            FlyerImportItemRepository flyerImportItemRepository,
            StoreRepository storeRepository,
            ProductVariantRepository productVariantRepository,
            FlyerVisionExtractor flyerVisionExtractor,
            StoreAliasResolutionService storeAliasResolutionService,
            FlyerOcrAdapter flyerOcrAdapter,
            PriceObservationService priceObservationService
    ) {
        this.flyerImportRepository = flyerImportRepository;
        this.flyerImportItemRepository = flyerImportItemRepository;
        this.storeRepository = storeRepository;
        this.productVariantRepository = productVariantRepository;
        this.flyerVisionExtractor = flyerVisionExtractor;
        this.storeAliasResolutionService = storeAliasResolutionService;
        this.flyerOcrAdapter = flyerOcrAdapter;
        this.priceObservationService = priceObservationService;
    }

    @Transactional
    public FlyerDetailResponse scanFlyer(
            UUID userId,
            MultipartFile image,
            UUID storeId,
            LocalDate validUntil
    ) {
        validateImage(image);
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));

        byte[] bytes;
        try {
            bytes = image.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Não foi possível ler a imagem do encarte enviada.");
        }

        String contentType = image.getContentType() != null ? image.getContentType() : "image/jpeg";
        ExtractedFlyerData extracted = flyerVisionExtractor.extract(bytes, contentType);
        LocalDate effectiveValidUntil = validUntil != null ? validUntil : extracted.validUntil();

        FlyerImport flyer = flyerImportRepository.save(
                new FlyerImport(userId, store, FlyerImportStatus.PENDING_REVIEW, effectiveValidUntil)
        );

        List<FlyerImportItem> items = new ArrayList<>();
        List<ExtractedFlyerItem> extractedItems = extracted.items() != null ? extracted.items() : List.of();
        int line = 1;
        for (ExtractedFlyerItem ext : extractedItems) {
            ProductVariant suggested = resolveSuggestedVariant(store.getId(), ext.rawDescription());
            items.add(new FlyerImportItem(
                    flyer,
                    line++,
                    ext.rawDescription().trim(),
                    ext.promoPrice().setScale(2, RoundingMode.HALF_UP),
                    suggested
            ));
        }
        List<FlyerImportItem> savedItems = flyerImportItemRepository.saveAll(items);
        List<FlyerItemResponse> itemResponses = savedItems.stream()
                .map(FlyerItemResponse::from)
                .toList();
        return FlyerDetailResponse.from(flyer, itemResponses);
    }

    @Transactional
    public ConfirmFlyerResponse confirmFlyer(UUID userId, UUID flyerId, ConfirmFlyerRequest request) {
        FlyerImport flyer = flyerImportRepository.findByIdAndUserId(flyerId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Importação de encarte não encontrada."));

        if (flyer.getStatus() == FlyerImportStatus.CONFIRMED) {
            throw new ConflictException("Este encarte já foi confirmado anteriormente.");
        }

        if (request.storeId() != null) {
            Store updatedStore = storeRepository.findById(request.storeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));
            flyer.setStore(updatedStore);
        }
        if (request.validUntil() != null) {
            flyer.setValidUntil(request.validUntil());
        }

        long linkedCount = request.items().stream()
                .filter(item -> item.productVariantId() != null)
                .count();
        if (linkedCount == 0) {
            throw new IllegalArgumentException("Vincule pelo menos uma oferta a um produto do catálogo.");
        }

        flyerImportItemRepository.deleteAllByFlyerImportId(flyer.getId());
        flyerImportItemRepository.flush();

        List<FlyerImportItem> toSave = new ArrayList<>(request.items().size());
        List<FlyerOfferEntry> offersToRecord = new ArrayList<>();
        int line = 1;
        for (ConfirmFlyerItemRequest reqItem : request.items()) {
            ProductVariant variant = null;
            if (reqItem.productVariantId() != null) {
                variant = productVariantRepository.findById(reqItem.productVariantId())
                        .orElseThrow(() -> new ResourceNotFoundException("Variante do produto não encontrada."));
                offersToRecord.add(new FlyerOfferEntry(variant.getId(), reqItem.promoPrice()));
            }
            toSave.add(new FlyerImportItem(
                    flyer,
                    line++,
                    reqItem.rawDescription().trim(),
                    reqItem.promoPrice().setScale(2, RoundingMode.HALF_UP),
                    variant
            ));
        }

        List<FlyerImportItem> savedItems = flyerImportItemRepository.saveAll(toSave);
        List<PriceObservation> recorded = priceObservationService.recordAll(
                flyerOcrAdapter.extractObservations(new FlyerBatchPayload(
                        flyer.getStore().getId(),
                        Instant.now(),
                        offersToRecord
                ))
        );

        flyer.setStatus(FlyerImportStatus.CONFIRMED);
        FlyerImport savedFlyer = flyerImportRepository.save(flyer);

        List<FlyerItemResponse> itemResponses = savedItems.stream()
                .map(FlyerItemResponse::from)
                .toList();
        return new ConfirmFlyerResponse(
                FlyerDetailResponse.from(savedFlyer, itemResponses),
                recorded.size()
        );
    }

    private ProductVariant resolveSuggestedVariant(UUID storeId, String rawDescription) {
        if (rawDescription == null || rawDescription.isBlank()) {
            return null;
        }
        StoreAliasResolutionService.AliasMatchResult aliasMatch = storeAliasResolutionService.resolve(
                storeId, null, rawDescription
        );
        if (aliasMatch.variant() != null) {
            return aliasMatch.variant();
        }
        List<ProductVariant> fuzzy = productVariantRepository.searchFuzzy(rawDescription.trim(), null, null, 1);
        return fuzzy.isEmpty() ? null : fuzzy.get(0);
    }

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new IllegalArgumentException("Envie a foto do encarte de ofertas.");
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("A imagem do encarte excede o limite de 10 MB.");
        }
        String contentType = image.getContentType();
        if (contentType != null && !contentType.startsWith("image/")) {
            throw new IllegalArgumentException("O arquivo enviado deve ser uma imagem (JPEG, PNG ou WebP).");
        }
    }
}
