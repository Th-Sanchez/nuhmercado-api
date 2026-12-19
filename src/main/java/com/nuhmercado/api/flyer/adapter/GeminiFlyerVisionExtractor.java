package com.nuhmercado.api.flyer.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData;
import com.nuhmercado.api.flyer.port.ExtractedFlyerData.ExtractedFlyerItem;
import com.nuhmercado.api.flyer.port.FlyerVisionExtractor;
import com.nuhmercado.api.receipt.adapter.VisionProperties;
import com.nuhmercado.api.shared.error.ReceiptExtractionFailedException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(prefix = "app.vision", name = "provider", havingValue = "gemini")
public class GeminiFlyerVisionExtractor implements FlyerVisionExtractor {

    private static final String EXTRACTION_PROMPT = """
            Analise a foto deste encarte/folheto de ofertas de supermercado brasileiro e retorne EXCLUSIVAMENTE um JSON válido com esta estrutura:
            {
              "validUntil": "YYYY-MM-DD ou null",
              "items": [
                {
                  "rawDescription": "nome completo do produto com marca e peso/volume",
                  "promoPrice": 0.00
                }
              ]
            }
            """;

    private final VisionProperties.GeminiProperties config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public GeminiFlyerVisionExtractor(VisionProperties properties, ObjectMapper objectMapper) {
        this.config = properties.gemini();
        this.objectMapper = objectMapper;
        if (config == null || config.apiKey() == null || config.apiKey().isBlank()) {
            throw new IllegalStateException("GEMINI_API_KEY é obrigatória quando VISION_PROVIDER=gemini.");
        }

        Duration timeout = Duration.ofSeconds(Math.max(config.timeoutSeconds(), 5));
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);

        this.restClient = RestClient.builder()
                .baseUrl(config.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public ExtractedFlyerData extract(byte[] imageBytes, String contentType) {
        try {
            String base64 = Base64.getEncoder().encodeToString(imageBytes);
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(
                                    Map.of("text", EXTRACTION_PROMPT),
                                    Map.of("inline_data", Map.of(
                                            "mime_type", contentType,
                                            "data", base64
                                    ))
                            )
                    )),
                    "generationConfig", Map.of("responseMimeType", "application/json")
            );

            String rawResponse = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent?key={key}", config.model(), config.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(rawResponse);
            String jsonText = root.path("candidates").path(0)
                    .path("content").path("parts").path(0)
                    .path("text").asText("");
            if (jsonText.isBlank()) {
                throw new ReceiptExtractionFailedException("O provedor de IA não retornou ofertas legíveis do encarte.");
            }

            JsonNode parsed = objectMapper.readTree(jsonText);
            LocalDate validUntil = null;
            String validStr = parsed.path("validUntil").asText(null);
            if (validStr != null && !validStr.isBlank()) {
                try {
                    validUntil = LocalDate.parse(validStr.trim());
                } catch (Exception ignored) {
                    validUntil = null;
                }
            }

            List<ExtractedFlyerItem> items = new ArrayList<>();
            for (JsonNode node : parsed.path("items")) {
                String desc = node.path("rawDescription").asText("").trim();
                BigDecimal price = node.path("promoPrice").isNumber()
                        ? node.path("promoPrice").decimalValue()
                        : null;
                if (!desc.isEmpty() && price != null && price.compareTo(BigDecimal.ZERO) > 0) {
                    items.add(new ExtractedFlyerItem(desc, price));
                }
            }

            return new ExtractedFlyerData(validUntil, items);
        } catch (ReceiptExtractionFailedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ReceiptExtractionFailedException("Falha ao processar a foto do encarte via IA Vision.", ex);
        }
    }
}
