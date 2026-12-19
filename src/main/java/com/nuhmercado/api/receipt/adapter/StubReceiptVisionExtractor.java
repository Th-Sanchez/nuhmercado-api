package com.nuhmercado.api.receipt.adapter;

import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.receipt.service.QrCodeMetadata;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Implementação determinística de fallback para desenvolvimento e testes sem chave externa de IA.
 */
@Component
@ConditionalOnProperty(prefix = "app.vision", name = "provider", havingValue = "stub", matchIfMissing = true)
public class StubReceiptVisionExtractor implements ReceiptVisionExtractor {

    @Override
    public ExtractedReceiptData extract(byte[] imageBytes, String contentType, QrCodeMetadata qrHint) {
        Instant purchasedAt = qrHint != null && qrHint.purchasedAt() != null
                ? qrHint.purchasedAt()
                : Instant.now();
        BigDecimal total = qrHint != null && qrHint.totalAmount() != null
                ? qrHint.totalAmount()
                : new BigDecimal("54.90");
        String cnpj = qrHint != null ? qrHint.cnpj() : null;

        List<ExtractedReceiptItem> items = List.of(
                new ExtractedReceiptItem(
                        "001",
                        "ARR BCO CAMIL T1 5KG",
                        new BigDecimal("1.000"),
                        "UN",
                        new BigDecimal("29.9000"),
                        BigDecimal.ZERO,
                        new BigDecimal("29.90")
                ),
                new ExtractedReceiptItem(
                        "002",
                        "CAFE PILAO TRAD 500G",
                        new BigDecimal("1.000"),
                        "UN",
                        new BigDecimal("25.0000"),
                        BigDecimal.ZERO,
                        new BigDecimal("25.00")
                )
        );

        return new ExtractedReceiptData(
                "Coop — Av. Goiás",
                cnpj,
                purchasedAt,
                total,
                items,
                Map.of(
                        "provider", "stub",
                        "imageSizeBytes", imageBytes != null ? imageBytes.length : 0,
                        "contentType", contentType != null ? contentType : "application/octet-stream"
                )
        );
    }
}
