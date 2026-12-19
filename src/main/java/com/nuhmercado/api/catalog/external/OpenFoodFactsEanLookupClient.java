package com.nuhmercado.api.catalog.external;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nuhmercado.api.catalog.dto.ExternalProductSuggestionResponse;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OpenFoodFactsEanLookupClient implements ExternalEanLookupClient {

    private static final Logger log = LoggerFactory.getLogger(OpenFoodFactsEanLookupClient.class);
    private static final String SOURCE = "OPEN_FOOD_FACTS";
    private static final Pattern QUANTITY_PATTERN = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(kg|g|gr|grm|l|lt|ml|un|und|unidade|unidades)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final boolean enabled;
    private final String baseUrl;
    private final Duration timeout;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenFoodFactsEanLookupClient(
            @Value("${app.catalog.open-food-facts.enabled:true}") boolean enabled,
            @Value("${app.catalog.open-food-facts.base-url:https://world.openfoodfacts.org}") String baseUrl,
            @Value("${app.catalog.open-food-facts.timeout-seconds:3}") int timeoutSeconds,
            ObjectMapper objectMapper
    ) {
        this.enabled = enabled;
        this.baseUrl = baseUrl != null ? baseUrl.replaceAll("/+$", "") : "https://world.openfoodfacts.org";
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();
    }

    @Override
    public Optional<ExternalProductSuggestionResponse> lookupByEan(String ean) {
        if (!enabled || ean == null || ean.isBlank()) {
            return Optional.empty();
        }

        try {
            URI uri = URI.create(
                    baseUrl + "/api/v2/product/" + ean
                            + ".json?fields=product_name,product_name_pt,brands,quantity,categories_tags"
            );
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .GET()
                    .timeout(timeout)
                    .header("User-Agent", "NuhMercado/1.0 (https://github.com/Th-Sanchez/nuhmercado-api)")
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.debug("Open Food Facts retornou HTTP {} para EAN {}", response.statusCode(), ean);
                return Optional.empty();
            }

            return parseResponseBody(response.body());
        } catch (Exception ex) {
            log.debug("Fallback silencioso do Open Food Facts para EAN {}: {}", ean, ex.getMessage());
            return Optional.empty();
        }
    }

    Optional<ExternalProductSuggestionResponse> parseResponseBody(String json) {
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }

        try {
            JsonNode root = objectMapper.readTree(json);
            if (root.path("status").asInt(0) != 1) {
                return Optional.empty();
            }
            JsonNode product = root.path("product");
            if (product.isMissingNode() || !product.isObject()) {
                return Optional.empty();
            }

            String productName = firstNonBlank(
                    product.path("product_name_pt").asText(null),
                    product.path("product_name").asText(null)
            );
            String rawBrands = product.path("brands").asText(null);
            String brand = null;
            if (rawBrands != null && !rawBrands.isBlank()) {
                String first = rawBrands.split(",")[0].trim();
                brand = first.isEmpty() ? null : first;
            }

            ParsedQuantity parsedQty = parseQuantity(product.path("quantity").asText(null));
            String category = extractCategory(product.path("categories_tags"));

            if (productName == null && brand == null) {
                return Optional.empty();
            }

            return Optional.of(new ExternalProductSuggestionResponse(
                    SOURCE,
                    productName,
                    brand,
                    parsedQty != null ? parsedQty.quantity() : null,
                    parsedQty != null ? parsedQty.unit() : null,
                    category
            ));
        } catch (Exception ex) {
            log.debug("JSON inválido recebido do Open Food Facts: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private ParsedQuantity parseQuantity(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Matcher matcher = QUANTITY_PATTERN.matcher(raw);
        if (!matcher.find()) {
            return null;
        }
        String numStr = matcher.group(1).replace(',', '.');
        String unitRaw = matcher.group(2).toLowerCase(Locale.ROOT);
        BigDecimal quantity;
        try {
            quantity = new BigDecimal(numStr);
        } catch (NumberFormatException ex) {
            return null;
        }
        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        String normalizedUnit = switch (unitRaw) {
            case "kg" -> "kg";
            case "g", "gr", "grm" -> "g";
            case "l", "lt" -> "L";
            case "ml" -> "ml";
            default -> "un";
        };
        return new ParsedQuantity(quantity, normalizedUnit);
    }

    private String extractCategory(JsonNode tags) {
        if (tags == null || !tags.isArray() || tags.isEmpty()) {
            return null;
        }
        String rawTag = tags.get(0).asText("");
        if (rawTag.isBlank()) {
            return null;
        }
        int colonIdx = rawTag.indexOf(':');
        String clean = (colonIdx >= 0 ? rawTag.substring(colonIdx + 1) : rawTag)
                .replace('-', ' ')
                .trim();
        if (clean.isEmpty()) {
            return null;
        }
        return clean.substring(0, 1).toUpperCase(Locale.ROOT) + clean.substring(1);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private record ParsedQuantity(BigDecimal quantity, String unit) {
    }
}
