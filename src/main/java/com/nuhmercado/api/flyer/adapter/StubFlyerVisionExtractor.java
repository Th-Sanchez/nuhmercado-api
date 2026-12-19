package com.nuhmercado.api.flyer.adapter;

import com.nuhmercado.api.flyer.port.ExtractedFlyerData;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData.ExtractedFlyerItem;
import com.nuhmercado.api.flyer.port.FlyerVisionExtractor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.vision", name = "provider", havingValue = "stub", matchIfMissing = true)
public class StubFlyerVisionExtractor implements FlyerVisionExtractor {

    @Override
    public ExtractedFlyerData extract(byte[] imageBytes, String contentType) {
        return new ExtractedFlyerData(
                LocalDate.now().plusDays(7),
                List.of(
                        new ExtractedFlyerItem("ARROZ CAMIL TIPO 1 5KG", new BigDecimal("24.90")),
                        new ExtractedFlyerItem("CAFE PILAO TRADICIONAL 500G", new BigDecimal("18.90")),
                        new ExtractedFlyerItem("LEITE INTEGRAL ITALAC 1L", new BigDecimal("4.49"))
                )
        );
    }
}
