package com.nuhmercado.api.receipt.repository;

import com.nuhmercado.api.receipt.domain.Receipt;
import com.nuhmercado.api.receipt.domain.ReceiptStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

    boolean existsByAccessKey(String accessKey);

    Optional<Receipt> findByAccessKey(String accessKey);

    Optional<Receipt> findByIdAndUserId(UUID id, UUID userId);

    List<Receipt> findAllByUserIdOrderByPurchasedAtDescCreatedAtDesc(UUID userId);

    @Query(
            value = """
                    SELECT r
                    FROM Receipt r
                    LEFT JOIN FETCH r.store
                    WHERE r.userId = :userId
                      AND r.status = :status
                    ORDER BY r.purchasedAt DESC NULLS LAST, r.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(r)
                    FROM Receipt r
                    WHERE r.userId = :userId
                      AND r.status = :status
                    """
    )
    Page<Receipt> findConfirmedByUserId(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT r
                    FROM Receipt r
                    LEFT JOIN FETCH r.store s
                    WHERE r.userId = :userId
                      AND r.status = :status
                      AND s.id = :storeId
                    ORDER BY r.purchasedAt DESC NULLS LAST, r.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(r)
                    FROM Receipt r
                    WHERE r.userId = :userId
                      AND r.status = :status
                      AND r.store.id = :storeId
                    """
    )
    Page<Receipt> findConfirmedByUserIdAndStoreId(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status,
            @Param("storeId") UUID storeId,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT r
                    FROM Receipt r
                    LEFT JOIN FETCH r.store
                    WHERE r.userId = :userId
                      AND r.status = :status
                      AND r.purchasedAt >= :from
                      AND r.purchasedAt < :to
                    ORDER BY r.purchasedAt DESC NULLS LAST, r.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(r)
                    FROM Receipt r
                    WHERE r.userId = :userId
                      AND r.status = :status
                      AND r.purchasedAt >= :from
                      AND r.purchasedAt < :to
                    """
    )
    Page<Receipt> findConfirmedByUserIdAndPeriod(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT r
                    FROM Receipt r
                    LEFT JOIN FETCH r.store s
                    WHERE r.userId = :userId
                      AND r.status = :status
                      AND s.id = :storeId
                      AND r.purchasedAt >= :from
                      AND r.purchasedAt < :to
                    ORDER BY r.purchasedAt DESC NULLS LAST, r.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(r)
                    FROM Receipt r
                    WHERE r.userId = :userId
                      AND r.status = :status
                      AND r.store.id = :storeId
                      AND r.purchasedAt >= :from
                      AND r.purchasedAt < :to
                    """
    )
    Page<Receipt> findConfirmedByUserIdAndStoreIdAndPeriod(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status,
            @Param("storeId") UUID storeId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable
    );

    @Query("""
            SELECT r
            FROM Receipt r
            LEFT JOIN FETCH r.store
            WHERE r.userId = :userId
              AND r.status = :status
              AND r.purchasedAt >= :from
              AND r.purchasedAt < :to
            ORDER BY r.purchasedAt DESC NULLS LAST, r.createdAt DESC
            """)
    List<Receipt> findAllConfirmedByUserIdAndPeriod(
            @Param("userId") UUID userId,
            @Param("status") ReceiptStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to
    );
}
