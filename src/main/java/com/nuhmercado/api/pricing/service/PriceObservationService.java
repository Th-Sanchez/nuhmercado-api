package com.nuhmercado.api.pricing.service;

import com.nuhmercado.api.catalog.domain.ProductVariant;
import com.nuhmercado.api.catalog.repository.ProductVariantRepository;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.port.NormalizedPriceInput;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.repository.StoreRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceObservationService {

    private final PriceObservationRepository priceObservationRepository;
    private final StoreRepository storeRepository;
    private final ProductVariantRepository productVariantRepository;

    public PriceObservationService(
            PriceObservationRepository priceObservationRepository,
            StoreRepository storeRepository,
            ProductVariantRepository productVariantRepository
    ) {
        this.priceObservationRepository = priceObservationRepository;
        this.storeRepository = storeRepository;
        this.productVariantRepository = productVariantRepository;
    }

    @Transactional
    public List<PriceObservation> recordAll(List<NormalizedPriceInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }

        List<PriceObservation> toSave = new ArrayList<>(inputs.size());
        for (NormalizedPriceInput input : inputs) {
            if (input.effectivePrice() == null || input.effectivePrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Preço observado deve ser maior que zero.");
            }

            Store store = storeRepository.findById(input.storeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));
            ProductVariant variant = productVariantRepository.findById(input.productVariantId())
                    .orElseThrow(() -> new ResourceNotFoundException("Variante do produto não encontrada."));

            BigDecimal normalizedUnitPrice = calculateNormalizedUnitPrice(input.effectivePrice(), variant.getBaseQuantity());
            toSave.add(new PriceObservation(
                    store,
                    variant,
                    input.receiptId(),
                    input.effectivePrice().setScale(2, RoundingMode.HALF_UP),
                    normalizedUnitPrice,
                    input.promo(),
                    input.source(),
                    input.observedAt()
            ));
        }

        return priceObservationRepository.saveAll(toSave);
    }

    public BigDecimal calculateNormalizedUnitPrice(BigDecimal effectivePrice, BigDecimal baseQuantity) {
        if (baseQuantity == null || baseQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Quantidade base da variante deve ser maior que zero.");
        }
        return effectivePrice.divide(baseQuantity, 4, RoundingMode.HALF_UP);
    }
}
