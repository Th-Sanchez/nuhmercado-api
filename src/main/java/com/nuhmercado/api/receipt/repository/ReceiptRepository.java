package com.nuhmercado.api.receipt.repository;

import com.nuhmercado.api.receipt.domain.Receipt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

    boolean existsByAccessKey(String accessKey);

    Optional<Receipt> findByAccessKey(String accessKey);

    Optional<Receipt> findByIdAndUserId(UUID id, UUID userId);

    List<Receipt> findAllByUserIdOrderByPurchasedAtDescCreatedAtDesc(UUID userId);
}
