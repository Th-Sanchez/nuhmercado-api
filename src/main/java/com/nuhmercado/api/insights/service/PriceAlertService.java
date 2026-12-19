package com.nuhmercado.api.insights.service;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.insights.domain.PriceAlert;
import com.nuhmercado.api.insights.dto.CreatePriceAlertRequest;
import com.nuhmercado.api.insights.dto.PriceAlertResponse;
import com.nuhmercado.api.insights.dto.UpdatePriceAlertRequest;
import com.nuhmercado.api.insights.repository.PriceAlertRepository;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.pricing.service.PriceFreshnessClassifier;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceAlertService {

    private final PriceAlertRepository priceAlertRepository;
    private final CanonicalProductRepository canonicalProductRepository;
    private final ProductVariantRepository productVariantRepository;
    private final PriceObservationRepository priceObservationRepository;
    private final PriceFreshnessClassifier freshnessClassifier;

    public PriceAlertService(
            PriceAlertRepository priceAlertRepository,
            CanonicalProductRepository canonicalProductRepository,
            ProductVariantRepository productVariantRepository,
            PriceObservationRepository priceObservationRepository,
            PriceFreshnessClassifier freshnessClassifier
    ) {
        this.priceAlertRepository = priceAlertRepository;
        this.canonicalProductRepository = canonicalProductRepository;
        this.productVariantRepository = productVariantRepository;
        this.priceObservationRepository = priceObservationRepository;
        this.freshnessClassifier = freshnessClassifier;
    }

    @Transactional
    public List<PriceAlertResponse> listAlerts(UUID userId, boolean onlyTriggered) {
        List<PriceAlert> alerts = priceAlertRepository.findAllWithDetailsByUserIdOrderByCreatedAtDesc(userId);
        if (alerts.isEmpty()) {
            return List.of();
        }

        Instant now = Instant.now();
        Instant cutoff = freshnessClassifier.validCutoff(now);
        Map<UUID, List<PriceObservation>> offersCache = new HashMap<>();
        List<PriceAlertResponse> responses = new ArrayList<>();

        for (PriceAlert alert : alerts) {
            PriceAlertResponse evaluated = evaluateAlert(alert, cutoff, now, offersCache);
            if (!onlyTriggered || evaluated.triggered()) {
                responses.add(evaluated);
            }
        }
        return responses;
    }

    @Transactional
    public PriceAlertResponse createAlert(UUID userId, CreatePriceAlertRequest request) {
        CanonicalProduct canonical = canonicalProductRepository.findById(request.canonicalProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Produto canônico não encontrado."));

        ProductVariant variant = null;
        if (request.productVariantId() != null) {
            variant = productVariantRepository.findById(request.productVariantId())
                    .orElseThrow(() -> new ResourceNotFoundException("Variante do produto não encontrada."));
            if (!variant.getCanonicalProduct().getId().equals(canonical.getId())) {
                throw new IllegalArgumentException("A variante informada não pertence ao produto canônico selecionado.");
            }
        }

        PriceAlert alert = new PriceAlert(
                userId,
                canonical,
                variant,
                request.targetNormalizedPrice().setScale(4, RoundingMode.HALF_UP)
        );
        PriceAlert saved = priceAlertRepository.save(alert);

        Instant now = Instant.now();
        return evaluateAlert(saved, freshnessClassifier.validCutoff(now), now, new HashMap<>());
    }

    @Transactional
    public PriceAlertResponse updateAlert(UUID userId, UUID alertId, UpdatePriceAlertRequest request) {
        PriceAlert alert = priceAlertRepository.findWithDetailsByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta de preço não encontrado."));

        if (request.targetNormalizedPrice() != null) {
            alert.setTargetNormalizedPrice(request.targetNormalizedPrice().setScale(4, RoundingMode.HALF_UP));
        }
        if (request.active() != null) {
            alert.setActive(request.active());
        }
        PriceAlert saved = priceAlertRepository.save(alert);

        Instant now = Instant.now();
        return evaluateAlert(saved, freshnessClassifier.validCutoff(now), now, new HashMap<>());
    }

    @Transactional
    public void deleteAlert(UUID userId, UUID alertId) {
        PriceAlert alert = priceAlertRepository.findWithDetailsByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta de preço não encontrado."));
        priceAlertRepository.delete(alert);
    }

    private PriceAlertResponse evaluateAlert(
            PriceAlert alert,
            Instant cutoff,
            Instant now,
            Map<UUID, List<PriceObservation>> offersCache
    ) {
        UUID canonicalId = alert.getCanonicalProduct().getId();
        UUID variantFilterId = alert.getProductVariant() != null ? alert.getProductVariant().getId() : null;

        List<PriceObservation> offers = offersCache.computeIfAbsent(canonicalId, id -> {
            List<UUID> ids = priceObservationRepository.findLatestObservationIdsByCanonicalProductId(id, cutoff);
            if (ids.isEmpty()) {
                return List.of();
            }
            return priceObservationRepository.findAllWithDetailsByIdIn(ids);
        });

        PriceObservation bestOffer = offers.stream()
                .filter(obs -> variantFilterId == null || variantFilterId.equals(obs.getProductVariant().getId()))
                .min(Comparator.comparing(PriceObservation::getNormalizedUnitPrice)
                        .thenComparing(PriceObservation::getObservedAt, Comparator.reverseOrder()))
                .orElse(null);

        boolean triggered = alert.isActive()
                && bestOffer != null
                && bestOffer.getNormalizedUnitPrice().compareTo(alert.getTargetNormalizedPrice()) <= 0;

        if (triggered && alert.getLastTriggeredAt() == null) {
            alert.setLastTriggeredAt(now);
            priceAlertRepository.save(alert);
        }

        return new PriceAlertResponse(
                alert.getId(),
                canonicalId,
                alert.getCanonicalProduct().getName(),
                alert.getCanonicalProduct().getBaseUnit(),
                variantFilterId,
                alert.getProductVariant() != null ? alert.getProductVariant().getVariantName() : null,
                alert.getTargetNormalizedPrice(),
                alert.isActive(),
                triggered,
                bestOffer != null ? bestOffer.getNormalizedUnitPrice() : null,
                bestOffer != null ? bestOffer.getPrice() : null,
                bestOffer != null ? bestOffer.getStore().getName() : null,
                bestOffer != null ? bestOffer.getProductVariant().getVariantName() : null,
                bestOffer != null ? bestOffer.getObservedAt() : null,
                alert.getLastTriggeredAt(),
                alert.getCreatedAt()
        );
    }
}
