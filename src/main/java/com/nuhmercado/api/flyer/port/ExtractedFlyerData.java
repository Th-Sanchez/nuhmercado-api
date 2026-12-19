package com.nuhmercado.api.flyer.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ExtractedFlyerData(
        LocalDate validUntil,
        List<ExtractedFlyerItem> items
) {
    public record ExtractedFlyerItem(
            String rawDescription,
            BigDecimal promoPrice
    ) {
    }
}
