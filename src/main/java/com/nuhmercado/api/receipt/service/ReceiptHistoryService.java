package com.nuhmercado.api.receipt.service;

import com.nuhmercado.api.catalog.domain.CanonicalProduct;
import com.nuhmercado.api.catalog.repository.CanonicalProductRepository;
import com.nuhmercado.api.pricing.domain.PriceObservation;
import com.nuhmercado.api.pricing.repository.PriceObservationRepository;
import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import com.nuhmercado.api.receipt.dto.MonthlySpendingSummaryResponse;
import com.nuhmercado.api.receipt.dto.PriceHistoryPointResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceHistoryDetailResponse;
import com.nuhmercado.api.receipt.dto.ProductPriceVariationResponse;
import com.nuhmercado.api.receipt.dto.ReceiptHistoryPageResponse;
import com.nuhmercado.api.receipt.dto.ReceiptSummaryResponse;
import com.nuhmercado.api.receipt.dto.StoreSpendingBreakdown;
import com.nuhmercado.api.receipt.repository.ReceiptItemRepository;
import com.nuhmercado.api.receipt.repository.ReceiptRepository;
import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptHistoryService {

    private static final ZoneId SAO_PAULO_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ReceiptRepository receiptRepository;
    private final ReceiptItemRepository receiptItemRepository;
    private final PriceObservationRepository priceObservationRepository;
    private final CanonicalProductRepository canonicalProductRepository;

    public ReceiptHistoryService(
            ReceiptRepository receiptRepository,
            ReceiptItemRepository receiptItemRepository,
            PriceObservationRepository priceObservationRepository,
            CanonicalProductRepository canonicalProductRepository
    ) {
        this.receiptRepository = receiptRepository;
        this.receiptItemRepository = receiptItemRepository;
        this.priceObservationRepository = priceObservationRepository;
        this.canonicalProductRepository = canonicalProductRepository;
    }

    @Transactional(readOnly = true)
    public ReceiptHistoryPageResponse listConfirmedReceipts(
            UUID userId,
            Integer year,
            Integer month,
            UUID storeId,
            int page,
            int size
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        YearMonth period = resolveOptionalPeriod(year, month);
        Page<Receipt> receiptsPage;
        if (period != null && storeId != null) {
            Instant from = monthStart(period);
            Instant to = monthEnd(period);
            receiptsPage = receiptRepository.findConfirmedByUserIdAndStoreIdAndPeriod(
                    userId, ReceiptStatus.CONFIRMED, storeId, from, to, pageable
            );
        } else if (period != null) {
            Instant from = monthStart(period);
            Instant to = monthEnd(period);
            receiptsPage = receiptRepository.findConfirmedByUserIdAndPeriod(
                    userId, ReceiptStatus.CONFIRMED, from, to, pageable
            );
        } else if (storeId != null) {
            receiptsPage = receiptRepository.findConfirmedByUserIdAndStoreId(
                    userId, ReceiptStatus.CONFIRMED, storeId, pageable
            );
        } else {
            receiptsPage = receiptRepository.findConfirmedByUserId(
                    userId, ReceiptStatus.CONFIRMED, pageable
            );
        }

        List<Receipt> receipts = receiptsPage.getContent();
        Map<UUID, Integer> itemCounts = loadItemCounts(receipts);
        List<ReceiptSummaryResponse> content = receipts.stream()
                .map(r -> ReceiptSummaryResponse.from(r, itemCounts.getOrDefault(r.getId(), 0)))
                .toList();

        return new ReceiptHistoryPageResponse(
                content,
                receiptsPage.getNumber(),
                receiptsPage.getSize(),
                receiptsPage.getTotalElements(),
                receiptsPage.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public MonthlySpendingSummaryResponse getMonthlySummary(UUID userId, Integer year, Integer month) {
        YearMonth period = resolveOptionalPeriod(year, month);
        if (period == null) {
            period = YearMonth.now(SAO_PAULO_ZONE);
        }

        Instant from = monthStart(period);
        Instant to = monthEnd(period);
        List<Receipt> receipts = receiptRepository.findAllConfirmedByUserIdAndPeriod(
                userId, ReceiptStatus.CONFIRMED, from, to
        );

        if (receipts.isEmpty()) {
            return new MonthlySpendingSummaryResponse(
                    period.getYear(),
                    period.getMonthValue(),
                    ZERO_MONEY,
                    0,
                    ZERO_MONEY,
                    List.of()
            );
        }

        BigDecimal totalSpent = BigDecimal.ZERO;
        Map<UUID, StoreAccumulator> byStoreMap = new HashMap<>();

        for (Receipt receipt : receipts) {
            BigDecimal amount = receipt.getTotalAmount() != null ? receipt.getTotalAmount() : BigDecimal.ZERO;
            totalSpent = totalSpent.add(amount);

            Store store = receipt.getStore();
            UUID storeId = store != null ? store.getId() : null;
            String storeName = store != null ? store.getName() : "Mercado não informado";
            StoreAccumulator acc = byStoreMap.computeIfAbsent(storeId, id -> new StoreAccumulator(id, storeName));
            acc.add(amount);
        }

        BigDecimal scaledTotal = totalSpent.setScale(2, RoundingMode.HALF_UP);
        int receiptCount = receipts.size();
        BigDecimal averageTicket = scaledTotal.divide(BigDecimal.valueOf(receiptCount), 2, RoundingMode.HALF_UP);

        List<StoreSpendingBreakdown> byStore = byStoreMap.values().stream()
                .map(acc -> {
                    BigDecimal storeTotal = acc.totalSpent.setScale(2, RoundingMode.HALF_UP);
                    BigDecimal percentage = scaledTotal.compareTo(BigDecimal.ZERO) > 0
                            ? storeTotal.multiply(HUNDRED).divide(scaledTotal, 2, RoundingMode.HALF_UP)
                            : ZERO_MONEY;
                    return new StoreSpendingBreakdown(
                            acc.storeId,
                            acc.storeName,
                            acc.receiptCount,
                            storeTotal,
                            percentage
                    );
                })
                .sorted(Comparator.comparing(StoreSpendingBreakdown::totalSpent).reversed()
                        .thenComparing(StoreSpendingBreakdown::storeName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new MonthlySpendingSummaryResponse(
                period.getYear(),
                period.getMonthValue(),
                scaledTotal,
                receiptCount,
                averageTicket,
                byStore
        );
    }

    @Transactional(readOnly = true)
    public List<ProductPriceVariationResponse> getPriceVariations(UUID userId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<PriceObservation> observations = priceObservationRepository.findConfirmedObservationsByUserId(
                userId, ReceiptStatus.CONFIRMED
        );

        Map<UUID, List<PriceObservation>> grouped = new LinkedHashMap<>();
        for (PriceObservation obs : observations) {
            UUID canonicalId = obs.getProductVariant().getCanonicalProduct().getId();
            grouped.computeIfAbsent(canonicalId, id -> new ArrayList<>()).add(obs);
        }

        List<ProductPriceVariationResponse> result = new ArrayList<>();
        for (List<PriceObservation> group : grouped.values()) {
            if (result.size() >= safeLimit) {
                break;
            }
            PriceObservation latest = group.get(0);
            PriceObservation previous = group.size() > 1 ? group.get(1) : null;
            CanonicalProduct canonical = latest.getProductVariant().getCanonicalProduct();

            BigDecimal previousNormalized = previous != null ? previous.getNormalizedUnitPrice() : null;
            Instant previousObservedAt = previous != null ? previous.getObservedAt() : null;
            BigDecimal variationPercent = calculateVariationPercent(
                    latest.getNormalizedUnitPrice(),
                    previousNormalized
            );

            result.add(new ProductPriceVariationResponse(
                    canonical.getId(),
                    canonical.getName(),
                    canonical.getBaseUnit(),
                    latest.getNormalizedUnitPrice(),
                    latest.getPrice(),
                    latest.getProductVariant().getVariantName(),
                    latest.getStore().getName(),
                    latest.getObservedAt(),
                    previousNormalized,
                    previousObservedAt,
                    variationPercent,
                    group.size()
            ));
        }

        return result;
    }

    @Transactional(readOnly = true)
    public ProductPriceHistoryDetailResponse getProductPriceHistory(UUID userId, UUID canonicalProductId) {
        CanonicalProduct canonical = canonicalProductRepository.findById(canonicalProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Produto canônico não encontrado."));

        List<PriceObservation> descObservations = priceObservationRepository
                .findConfirmedObservationsByUserIdAndCanonicalProductId(
                        userId, ReceiptStatus.CONFIRMED, canonicalProductId
                );

        BigDecimal latestNormalized = descObservations.isEmpty()
                ? null
                : descObservations.get(0).getNormalizedUnitPrice();
        BigDecimal previousNormalized = descObservations.size() > 1
                ? descObservations.get(1).getNormalizedUnitPrice()
                : null;
        BigDecimal variationPercent = calculateVariationPercent(latestNormalized, previousNormalized);

        List<PriceObservation> chronological = new ArrayList<>(descObservations);
        Collections.reverse(chronological);

        List<PriceHistoryPointResponse> points = chronological.stream()
                .map(po -> new PriceHistoryPointResponse(
                        po.getObservedAt(),
                        po.getStore().getName(),
                        po.getProductVariant().getVariantName(),
                        po.getPrice(),
                        po.getNormalizedUnitPrice(),
                        po.isPromo()
                ))
                .toList();

        return new ProductPriceHistoryDetailResponse(
                canonical.getId(),
                canonical.getName(),
                canonical.getBaseUnit(),
                latestNormalized,
                previousNormalized,
                variationPercent,
                points
        );
    }

    private Map<UUID, Integer> loadItemCounts(List<Receipt> receipts) {
        if (receipts.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = receipts.stream().map(Receipt::getId).toList();
        Map<UUID, Integer> counts = new HashMap<>();
        for (Object[] row : receiptItemRepository.countItemsByReceiptIds(ids)) {
            UUID receiptId = (UUID) row[0];
            Long count = (Long) row[1];
            counts.put(receiptId, count.intValue());
        }
        return counts;
    }

    private YearMonth resolveOptionalPeriod(Integer year, Integer month) {
        if (year == null && month == null) {
            return null;
        }
        if (year == null || month == null) {
            throw new IllegalArgumentException("Informe ano e mês juntos para filtrar por período.");
        }
        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("Ano inválido. Use um valor entre 2000 e 2100.");
        }
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Mês inválido. Use um valor entre 1 e 12.");
        }
        return YearMonth.of(year, month);
    }

    private Instant monthStart(YearMonth period) {
        return period.atDay(1).atStartOfDay(SAO_PAULO_ZONE).toInstant();
    }

    private Instant monthEnd(YearMonth period) {
        return period.plusMonths(1).atDay(1).atStartOfDay(SAO_PAULO_ZONE).toInstant();
    }

    private BigDecimal calculateVariationPercent(BigDecimal latest, BigDecimal previous) {
        if (latest == null || previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return latest.subtract(previous)
                .multiply(HUNDRED)
                .divide(previous, 2, RoundingMode.HALF_UP);
    }

    private static final class StoreAccumulator {
        private final UUID storeId;
        private final String storeName;
        private int receiptCount = 0;
        private BigDecimal totalSpent = BigDecimal.ZERO;

        private StoreAccumulator(UUID storeId, String storeName) {
            this.storeId = storeId;
            this.storeName = storeName;
        }

        private void add(BigDecimal amount) {
            this.receiptCount++;
            this.totalSpent = this.totalSpent.add(amount);
        }
    }
}
