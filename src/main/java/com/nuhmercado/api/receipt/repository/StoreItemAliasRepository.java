package com.nuhmercado.api.receipt.repository;

import com.nuhmercado.api.receipt.domain.StoreItemAlias;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreItemAliasRepository extends JpaRepository<StoreItemAlias, UUID> {

    Optional<StoreItemAlias> findByStoreIdAndRawCode(UUID storeId, String rawCode);

    Optional<StoreItemAlias> findByStoreIdAndRawDescriptionIgnoreCase(UUID storeId, String rawDescription);
}
