package com.nuhmercado.api.receipt.adapter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData;
import com.nuhmercado.api.receipt.port.ExtractedReceiptData.ExtractedReceiptItem;
import com.nuhmercado.api.receipt.port.ReceiptVisionExtractor;
import com.nuhmercado.api.receipt.service.QrCodeMetadata;
import com.nuhmercado.api.shared.error.ReceiptExtractionFailedException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Adaptador real para extração estruturada de cupons fiscais via Gemini Multimodal Vision API.
 */
@Component
@ConditionalOnProperty(prefix = "app.vision", name = "provider", havingValue = "gemini")
public class GeminiReceiptVisionExtractor implements ReceiptVisionExtractor {

    private static final String EXTRACTION_PROMPT = """
            Analise a foto deste cupom fiscal de supermercado brasileiro e retorne EXCLUSIVAMENTE um JSON válido com esta estrutura:
            {
              "storeName": "string ou null",
              "storeCnpj": "apenas 14 dígitos ou null",
              "purchasedAt": "ISO-8601 com fuso ou null",
              "totalAmount": 0.00,
              "items": [
                {
                  "rawCode": "código interno ou null",
                  "rawDescription": "descrição exatamente como no cupom",
                  "quantity": 1.0,
                  "unit": "UN/KG/L ou null",
                  "unitPrice": 0.00,
                  "discount": 0.00,
                  "totalPrice": 0.00
                }
              ]
            }
            """;

    private final VisionProperties.GeminiProperties config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public GeminiReceiptVisionExtractor(VisionProperties properties, ObjectMapper objectMapper) {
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
    public ExtractedReceiptData extract(byte[] imageBytes, String contentType, QrCodeMetadata qrHint) {
        try {
            String base64 = Base64.getEncoder().encodeToString(imageBytes);
            String prompt = buildPrompt(qrHint);

            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(
                                    Map.of("text", prompt),
                                    Map.of("inline_data", Map.of(
                                            "mime_type", contentType,
                                            "data", base64
                                    ))
                            )
                    )),
                    "generationConfig", Map.of(
                            "temperature", 0.0,
                            "responseMimeType", "application/json"
                    )
            );

            String rawApiResponse = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent?key={key}", config.model(), config.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(rawApiResponse);
            String jsonText = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
            if (jsonText == null || jsonText.isBlank()) {
                throw new ReceiptExtractionFailedException("O provedor de IA não retornou dados estruturados para a imagem.");
            }

            JsonNode extracted = objectMapper.readTree(jsonText);
            return mapExtracted(extracted, qrHint);
        } catch (ReceiptExtractionFailedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ReceiptExtractionFailedException(
                    "Não foi possível ler os itens da notinha. Verifique a nitidez da foto e tente novamente.",
                    ex
            );
        }
    }

    private String buildPrompt(QrCodeMetadata qrHint) {
        if (qrHint == null || (!qrHint.hasAccessKey() && qrHint.cnpj() == null)) {
            return EXTRACTION_PROMPT;
        }
        return EXTRACTION_PROMPT + "\nDica do QR Code: cnpj=" + qrHint.cnpj()
                + ", total=" + qrHint.totalAmount()
                + ", purchasedAt=" + qrHint.purchasedAt();
    }

    private ExtractedReceiptData mapExtracted(JsonNode node, QrCodeMetadata qrHint) {
        String storeName = nullableText(node, "storeName");
        String storeCnpj = nullableText(node, "storeCnpj");
        if (storeCnpj != null) {
            String digits = storeCnpj.replaceAll("\\D", "");
            storeCnpj = digits.length() == 14 ? digits : null;
        }
        if (storeCnpj == null && qrHint != null) {
            storeCnpj = qrHint.cnpj();
        }

        Instant purchasedAt = parseInstant(nullableText(node, "purchasedAt"));
        if (purchasedAt == null && qrHint != null) {
            purchasedAt = qrHint.purchasedAt();
        }

        BigDecimal totalAmount = parseDecimal(node.path("totalAmount"));
        if (totalAmount == null && qrHint != null) {
            totalAmount = qrHint.totalAmount();
        }

        List<ExtractedReceiptItem> items = new ArrayList<>();
        for (JsonNode itemNode : node.path("items")) {
            String description = nullableText(itemNode, "rawDescription");
            BigDecimal qty = parseDecimal(itemNode.path("quantity"));
            BigDecimal totalPrice = parseDecimal(itemNode.path("totalPrice"));
            if (description == null || qty == null || totalPrice == null) {
                continue;
            }
            BigDecimal unitPrice = parseDecimal(itemNode.path("unitPrice"));
            BigDecimal discount = parseDecimal(itemNode.path("discount"));
            items.add(new ExtractedReceiptItem(
                    nullableText(itemNode, "rawCode"),
                    description,
                    qty,
                    nullableText(itemNode, "unit"),
                    unitPrice != null ? unitPrice : totalPrice,
                    discount != null ? discount : BigDecimal.ZERO,
                    totalPrice
            ));
        }

        Map<String, Object> rawPayload = objectMapper.convertValue(node, new TypeReference<>() {});
        return new ExtractedReceiptData(storeName, storeCnpj, purchasedAt, totalAmount, List.copyOf(items), rawPayload);
    }

    private String nullableText(JsonNode node, String field) {
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        String text = child.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private BigDecimal parseDecimal(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(node.asText().trim().replace(",", "."));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Instant parseInstant(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(raw).toInstant();
        } catch (Exception ex) {
            return null;
        }
    }
}
