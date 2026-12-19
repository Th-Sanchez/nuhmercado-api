package com.nuhmercado.api.pricing.port;

import com.nuhmercado.api.pricing.domain.PriceSource;
import java.util.List;

/**
 * Porta desacoplada para ingestão de observações de preço de múltiplas fontes
 * (ex.: ReceiptScanAdapter, ManualPriceAdapter, FlyerOcrAdapter, ExternalApiAdapter).
 *
 * @param <T> payload específico da fonte de origem
 */
public interface PriceSourceAdapter<T> {

    PriceSource sourceType();

    List<NormalizedPriceInput> extractObservations(T sourcePayload);
}
