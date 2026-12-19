package com.nuhmercado.api.shoppinglist.repository;

import com.nuhmercado.api.shoppinglist.domain.ShoppingList;
import com.nuhmercado.api.shoppinglist.domain.ShoppingListStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShoppingListRepository extends JpaRepository<ShoppingList, UUID> {

    List<ShoppingList> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);

    List<ShoppingList> findAllByUserIdAndStatusOrderByUpdatedAtDesc(UUID userId, ShoppingListStatus status);

    Optional<ShoppingList> findByIdAndUserId(UUID id, UUID userId);
}
