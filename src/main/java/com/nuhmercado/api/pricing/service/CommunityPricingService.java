package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.pricing.adapter.ManualPriceAdapter;
import com.nuhmercado.api.pricing.domain.PriceFreshness;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.dto.ManualPriceObservationRequest;
import com.nuhmercado.api.pricing.dto.PriceOfferResponse;
import com.nuhmercado.api.pricing.dto.ProductOffersResponse;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommunityPricingService {

    private static final Instant ALL_TIME_CUTOFF = Instant.EPOCH;

    private final CanonicalProductRepository canonicalProductRepository;
    private final PriceObservationRepository priceObservationRepository;
    private final PriceObservationService priceObservationService;
    private final ManualPriceAdapter manualPriceAdapter;
    private final PriceFreshnessClassifier freshnessClassifier;

    public CommunityPricingService(
            CanonicalProductRepository canonicalProductRepository,
            PriceObservationRepository priceObservationRepository,
            PriceObservationService priceObservationService,
            ManualPriceAdapter manualPriceAdapter,
            PriceFreshnessClassifier freshnessClassifier
    ) {
        this.canonicalProductRepository = canonicalProductRepository;
        this.priceObservationRepository = priceObservationRepository;
        this.priceObservationService = priceObservationService;
        this.manualPriceAdapter = manualPriceAdapter;
        this.freshnessClassifier = freshnessClassifier;
    }

    @Transactional(readOnly = true)
    public ProductOffersResponse getProductOffers(UUID canonicalProductId, boolean includeExpired) {
        CanonicalProduct canonical = canonicalProductRepository.findById(canonicalProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Produto canônico não encontrado."));

        Instant now = Instant.now();
        Instant cutoff = includeExpired ? ALL_TIME_CUTOFF : freshnessClassifier.validCutoff(now);

        List<UUID> latestIds = priceObservationRepository.findLatestObservationIdsByCanonicalProductId(
                canonicalProductId,
                cutoff
        );

        if (latestIds.isEmpty()) {
            return new ProductOffersResponse(
                    canonical.getId(),
                    canonical.getName(),
                    canonical.getBaseUnit(),
                    0,
                    null,
                    List.of()
            );
        }

        List<PriceOfferResponse> offers = priceObservationRepository.findAllWithDetailsByIdIn(latestIds).stream()
                .map(po -> toOfferResponse(po, now))
                .sorted(Comparator.comparing(PriceOfferResponse::normalizedUnitPrice)
                        .thenComparing(PriceOfferResponse::observedAt, Comparator.reverseOrder()))
                .toList();

        BigDecimal lowest = offers.get(0).normalizedUnitPrice();
        return new ProductOffersResponse(
                canonical.getId(),
                canonical.getName(),
                canonical.getBaseUnit(),
                offers.size(),
                lowest,
                offers
        );
    }

    @Transactional
    public PriceOfferResponse recordManualPrice(ManualPriceObservationRequest request) {
        List<NormalizedPriceInput> inputs = manualPriceAdapter.extractObservations(request);
        PriceObservation saved = priceObservationService.recordAll(inputs).get(0);
        Instant now = Instant.now();
        return toOfferResponse(saved, now);
    }

    private PriceOfferResponse toOfferResponse(PriceObservation observation, Instant referenceTime) {
        long ageInDays = freshnessClassifier.ageInDays(observation.getObservedAt(), referenceTime);
        PriceFreshness freshness = freshnessClassifier.classify(observation.getObservedAt(), referenceTime);
        return PriceOfferResponse.from(observation, ageInDays, freshness);
    }
}
