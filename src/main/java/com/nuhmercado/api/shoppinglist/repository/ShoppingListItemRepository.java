package com.nuhmercado.api.shoppinglist.repository;

import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShoppingListItemRepository extends JpaRepository<ShoppingListItem, UUID> {

    List<ShoppingListItem> findAllByShoppingListIdOrderByStatusAscCreatedAtAsc(UUID shoppingListId);

    Optional<ShoppingListItem> findByIdAndShoppingListId(UUID id, UUID shoppingListId);

    long countByShoppingListIdAndStatus(UUID shoppingListId, ShoppingListItemStatus status);

    @Query("""
            SELECT i
            FROM ShoppingListItem i
            JOIN FETCH i.canonicalProduct cp
            LEFT JOIN FETCH i.preferredVariant pv
            WHERE i.shoppingList.id = :shoppingListId
              AND i.status = :status
            ORDER BY i.createdAt ASC
            """)
    List<ShoppingListItem> findAllWithDetailsByShoppingListIdAndStatus(
            @Param("shoppingListId") UUID shoppingListId,
            @Param("status") ShoppingListItemStatus status
    );
}
