package com.nuhmercado.api.store.service;

import com.nuhmercado.api.shared.error.ResourceNotFoundException;
import com.nuhmercado.api.store.domain.Store;
import com.nuhmercado.api.store.domain.StoreReview;
import com.nuhmercado.api.store.dto.StoreRatingSummaryResponse;
import com.nuhmercado.api.store.dto.StoreReviewItemResponse;
import com.nuhmercado.api.store.dto.StoreReviewsOverviewResponse;
import com.nuhmercado.api.store.dto.UpsertStoreReviewRequest;
import com.nuhmercado.api.store.repository.StoreRatingSummaryProjection;
import com.nuhmercado.api.store.repository.StoreRepository;
import com.nuhmercado.api.store.repository.StoreReviewRepository;
import com.nuhmercado.api.user.domain.User;
import com.nuhmercado.api.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoreReviewService {

    private final StoreReviewRepository storeReviewRepository;
    private final StoreRepository storeRepository;
    private final UserRepository userRepository;

    public StoreReviewService(
            StoreReviewRepository storeReviewRepository,
            StoreRepository storeRepository,
            UserRepository userRepository
    ) {
        this.storeReviewRepository = storeReviewRepository;
        this.storeRepository = storeRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public StoreReviewsOverviewResponse getStoreReviews(UUID userId, UUID storeId) {
        Store store = findStoreOrThrow(storeId);
        List<StoreReview> entities = storeReviewRepository.findAllWithUserByStoreIdOrderByUpdatedAtDesc(storeId);

        List<StoreReviewItemResponse> items = entities.stream()
                .map(review -> toItemResponse(review, userId))
                .toList();
        StoreReviewItemResponse myReview = items.stream()
                .filter(StoreReviewItemResponse::mine)
                .findFirst()
                .orElse(null);

        StoreRatingSummaryResponse summary = getRatingSummariesByStoreIds(List.of(storeId))
                .getOrDefault(storeId, StoreRatingSummaryResponse.empty(storeId));

        return new StoreReviewsOverviewResponse(
                store.getId(),
                store.getName(),
                summary,
                myReview,
                items
        );
    }

    @Transactional
    public StoreReviewItemResponse upsertMyReview(UUID userId, UUID storeId, UpsertStoreReviewRequest request) {
        Store store = findStoreOrThrow(storeId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        String sanitizedComment = normalizeComment(request.comment());
        StoreReview review = storeReviewRepository.findByStoreIdAndUserId(storeId, userId)
                .map(existing -> {
                    existing.updateRatings(
                            request.cleanlinessRating(),
                            request.infrastructureRating(),
                            request.productQualityRating(),
                            request.serviceCheckoutRating(),
                            sanitizedComment
                    );
                    return existing;
                })
                .orElseGet(() -> new StoreReview(
                        store,
                        user,
                        request.cleanlinessRating(),
                        request.infrastructureRating(),
                        request.productQualityRating(),
                        request.serviceCheckoutRating(),
                        sanitizedComment
                ));

        StoreReview saved = storeReviewRepository.save(review);
        return toItemResponse(saved, userId);
    }

    @Transactional
    public void deleteMyReview(UUID userId, UUID storeId) {
        findStoreOrThrow(storeId);
        StoreReview review = storeReviewRepository.findByStoreIdAndUserId(storeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Você ainda não avaliou este mercado."));
        storeReviewRepository.delete(review);
    }

    @Transactional(readOnly = true)
    public Map<UUID, StoreRatingSummaryResponse> getRatingSummariesByStoreIds(Collection<UUID> storeIds) {
        if (storeIds == null || storeIds.isEmpty()) {
            return Map.of();
        }
        List<StoreRatingSummaryProjection> rows = storeReviewRepository.summarizeByStoreIds(storeIds);
        Map<UUID, StoreRatingSummaryResponse> map = new HashMap<>(rows.size());
        for (StoreRatingSummaryProjection row : rows) {
            map.put(row.getStoreId(), new StoreRatingSummaryResponse(
                    row.getStoreId(),
                    row.getRatingsCount(),
                    toScale2(row.getAverageRating()),
                    toScale2(row.getAverageCleanliness()),
                    toScale2(row.getAverageInfrastructure()),
                    toScale2(row.getAverageProductQuality()),
                    toScale2(row.getAverageServiceCheckout())
            ));
        }
        return map;
    }

    static String maskAuthorName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "Vizinho";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        String lastInitial = parts[parts.length - 1].substring(0, 1).toUpperCase();
        return parts[0] + " " + lastInitial + ".";
    }

    private StoreReviewItemResponse toItemResponse(StoreReview review, UUID currentUserId) {
        boolean mine = currentUserId != null && currentUserId.equals(review.getUser().getId());
        return new StoreReviewItemResponse(
                review.getId(),
                review.getStore().getId(),
                maskAuthorName(review.getUser().getName()),
                mine,
                review.getCleanlinessRating(),
                review.getInfrastructureRating(),
                review.getProductQualityRating(),
                review.getServiceCheckoutRating(),
                review.getOverallRating(),
                review.getComment(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }

    private Store findStoreOrThrow(UUID storeId) {
        return storeRepository.findById(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Mercado não encontrado."));
    }

    private String normalizeComment(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.trim();
    }

    private BigDecimal toScale2(Double value) {
        if (value == null || !Double.isFinite(value)) {
            return null;
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
