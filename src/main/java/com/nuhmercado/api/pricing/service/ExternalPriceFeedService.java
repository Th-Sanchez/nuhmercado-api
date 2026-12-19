package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.pricing.adapter.JsonExternalPriceFeedAdapter;
import com.nuhmercado.api.pricing.adapter.JsonExternalPriceFeedAdapter.ResolvedFeedBatch;
import com.nuhmercado.api.pricing.adapter.JsonExternalPriceFeedAdapter.ResolvedFeedItem;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportRequest;
import com.nuhmercado.api.pricing.dto.ExternalFeedImportResponse;
import com.nuhmercado.api.pricing.dto.ExternalFeedOfferItemRequest;
import com.nuhmercado.api.pricing.dto.PriceOfferResponse;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExternalPriceFeedService {

    private final StoreRepository storeRepository;
    private final ProductVariantRepository productVariantRepository;
    private final JsonExternalPriceFeedAdapter feedAdapter;
    private final PriceObservationService priceObservationService;
    private final PriceFreshnessClassifier freshnessClassifier;

    public ExternalPriceFeedService(
            StoreRepository storeRepository,
            ProductVariantRepository productVariantRepository,
            JsonExternalPriceFeedAdapter feedAdapter,
            PriceObservationService priceObservationService,
            PriceFreshnessClassifier freshnessClassifier
    ) {
        this.storeRepository = storeRepository;
        this.productVariantRepository = productVariantRepository;
        this.feedAdapter = feedAdapter;
        this.priceObservationService = priceObservationService;
        this.freshnessClassifier = freshnessClassifier;
    }

    @Transactional
    public ExternalFeedImportResponse importJsonFeed(ExternalFeedImportRequest request) {
        Store store = storeRepository.findById(request.storeId())
                .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));

        List<ResolvedFeedItem> resolved = new ArrayList<>();
        List<String> skippedReasons = new ArrayList<>();

        for (int i = 0; i < request.items().size(); i++) {
            ExternalFeedOfferItemRequest item = request.items().get(i);
            int idx = i + 1;

            Optional<ProductVariant> variantOpt = resolveVariant(item);
            if (variantOpt.isEmpty()) {
                skippedReasons.add("Item #" + idx + ": variante não encontrada (variantId/EAN ausente ou inexistente).");
                continue;
            }
            resolved.add(new ResolvedFeedItem(
                    variantOpt.get().getId(),
                    item.price(),
                    item.promo(),
                    item.observedAt()
            ));
        }

        List<PriceObservation> saved = priceObservationService.recordAll(
                feedAdapter.extractObservations(new ResolvedFeedBatch(store.getId(), resolved))
        );

        Instant now = Instant.now();
        List<PriceOfferResponse> offers = saved.stream()
                .map(obs -> PriceOfferResponse.from(
                        obs,
                        freshnessClassifier.ageInDays(obs.getObservedAt(), now),
                        freshnessClassifier.classify(obs.getObservedAt(), now)
                ))
                .toList();

        return new ExternalFeedImportResponse(
                request.feedName().trim(),
                store.getId(),
                store.getName(),
                request.items().size(),
                offers.size(),
                skippedReasons.size(),
                skippedReasons,
                offers
        );
    }

    private Optional<ProductVariant> resolveVariant(ExternalFeedOfferItemRequest item) {
        if (item.productVariantId() != null) {
            return productVariantRepository.findById(item.productVariantId());
        }
        if (item.ean() != null && !item.ean().isBlank()) {
            String digits = item.ean().replaceAll("\\D", "");
            if (digits.length() >= 8 && digits.length() <= 14) {
                return productVariantRepository.findWithCanonicalProductByEan(digits);
            }
        }
        return Optional.empty();
    }
}
