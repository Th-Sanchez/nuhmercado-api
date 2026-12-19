package com.nuhmercado.api.receipt.repository;

import com.nuhmercado.api.receipt.domain.ReceiptItem;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReceiptItemRepository extends JpaRepository<ReceiptItem, UUID> {

    List<ReceiptItem> findAllByReceiptIdOrderByLineNumberAsc(UUID receiptId);

    @Query("""
            SELECT ri.receipt.id, COUNT(ri)
            FROM ReceiptItem ri
            WHERE ri.receipt.id IN :receiptIds
            GROUP BY ri.receipt.id
            """)
    List<Object[]> countItemsByReceiptIds(@Param("receiptIds") Collection<UUID> receiptIds);
}
