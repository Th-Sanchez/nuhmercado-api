package com.nuhmercado.api.receipt.port;

import com.nuhmercado.api.receipt.service.QrCodeMetadata;

public interface ReceiptVisionExtractor {

    ExtractedReceiptData extract(byte[] imageBytes, String contentType, QrCodeMetadata qrHint);
}
