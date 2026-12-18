package com.nuhmercado.api.shared.security;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        String secret,
        long accessTokenExpirationSeconds,
        long refreshTokenExpirationSeconds
) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            issuer = "nuhmercado-api";
        }
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("app.jwt.secret deve conter pelo menos 32 bytes em UTF-8.");
        }
        if (accessTokenExpirationSeconds <= 0) {
            throw new IllegalArgumentException("app.jwt.access-token-expiration-seconds deve ser maior que zero.");
        }
        if (refreshTokenExpirationSeconds <= 0) {
            throw new IllegalArgumentException("app.jwt.refresh-token-expiration-seconds deve ser maior que zero.");
        }
    }
}
