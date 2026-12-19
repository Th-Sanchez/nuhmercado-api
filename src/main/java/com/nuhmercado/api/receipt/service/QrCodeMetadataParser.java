package com.nuhmercado.api.receipt.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Extrai metadados locais de QR Codes de NFC-e e CF-e-SAT (SP) sem realizar scraping.
 */
@Component
public class QrCodeMetadataParser {

    private static final Pattern ACCESS_KEY_PATTERN = Pattern.compile("(?<!\\d)([0-9]{44})(?!\\d)");
    private static final DateTimeFormatter SAT_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId SAO_PAULO_ZONE = ZoneId.of("America/Sao_Paulo");

    public QrCodeMetadata parse(String qrCodeRaw, String explicitAccessKey) {
        String accessKey = normalizeAccessKey(explicitAccessKey);
        Instant purchasedAt = null;
        BigDecimal totalAmount = null;

        if (qrCodeRaw != null && !qrCodeRaw.isBlank()) {
            String trimmed = qrCodeRaw.trim();
            if (accessKey == null) {
                Matcher keyMatcher = ACCESS_KEY_PATTERN.matcher(trimmed);
                if (keyMatcher.find()) {
                    accessKey = keyMatcher.group(1);
                }
            }

            // Formato CF-e-SAT SP: chave44|YYYYMMDDHHMMSS|valorTotal|cpfCnpj|assinatura
            if (!trimmed.startsWith("http") && trimmed.contains("|")) {
                String[] parts = trimmed.split("\\|");
                if (parts.length >= 2) {
                    purchasedAt = parseSatTimestamp(parts[1]);
                }
                if (parts.length >= 3) {
                    totalAmount = parseDecimalSafe(parts[2]);
                }
            }
        }

        String cnpj = extractCnpjFromAccessKey(accessKey);
        return new QrCodeMetadata(accessKey, cnpj, purchasedAt, totalAmount);
    }

    private String normalizeAccessKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String digits = rawKey.replaceAll("\\D", "");
        return digits.length() == 44 ? digits : null;
    }

    private String extractCnpjFromAccessKey(String accessKey) {
        if (accessKey == null || accessKey.length() != 44) {
            return null;
        }
        // Na chave fiscal brasileira (NFC-e / SAT), o CNPJ do emitente ocupa as posições 6..20.
        return accessKey.substring(6, 20);
    }

    private Instant parseSatTimestamp(String raw) {
        if (raw == null || raw.length() != 14) {
            return null;
        }
        try {
            LocalDateTime localDateTime = LocalDateTime.parse(raw, SAT_DATE_TIME_FORMAT);
            return localDateTime.atZone(SAO_PAULO_ZONE).toInstant();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private BigDecimal parseDecimalSafe(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim().replace(",", "."));
            return value.compareTo(BigDecimal.ZERO) >= 0 ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
