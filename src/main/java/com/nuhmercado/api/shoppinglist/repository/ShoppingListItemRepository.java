package com.nuhmercado.api.shoppinglist.repository;

import com.nuhmercado.api.shoppinglist.domain.ShoppingListItem;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListItemStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShoppingListItemRepository extends JpaRepository<ShoppingListItem, UUID> {

    List<ShoppingListItem> findAllByShoppingListIdOrderByStatusAscCreatedAtAsc(UUID shoppingListId);

    Optional<ShoppingListItem> findByIdAndShoppingListId(UUID id, UUID shoppingListId);

    long countByShoppingListIdAndStatus(UUID shoppingListId, ShoppingListItemStatus status);
}
