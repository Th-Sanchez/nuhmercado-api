package com.nuhmercado.api.receipt.adapter;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.vision")
public record VisionProperties(
        String provider,
        GeminiProperties gemini
) {
    public record GeminiProperties(
            String apiKey,
            String model,
            String baseUrl,
            int timeoutSeconds
    ) {
    }
}
