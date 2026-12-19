package com.nuhmercado.api.pricing.port;

import com.nuhmercado.api.pricing.domain.PriceSource;

public interface ExternalPriceFeedAdapter<T> extends PriceSourceAdapter<T> {

    String feedName();

    @Override
    default PriceSource sourceType() {
        return PriceSource.EXTERNAL_API;
    }
}
