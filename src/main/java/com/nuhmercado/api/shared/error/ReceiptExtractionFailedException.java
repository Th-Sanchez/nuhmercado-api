package com.nuhmercado.api.shared.error;

public class ReceiptExtractionFailedException extends RuntimeException {

    public ReceiptExtractionFailedException(String message) {
        super(message);
    }

    public ReceiptExtractionFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
