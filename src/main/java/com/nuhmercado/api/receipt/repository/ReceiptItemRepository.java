package com.nuhmercado.api.receipt.repository;

import com.nuhmercado.api.receipt.domain.ReceiptItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptItemRepository extends JpaRepository<ReceiptItem, UUID> {

    List<ReceiptItem> findAllByReceiptIdOrderByLineNumberAsc(UUID receiptId);
}
