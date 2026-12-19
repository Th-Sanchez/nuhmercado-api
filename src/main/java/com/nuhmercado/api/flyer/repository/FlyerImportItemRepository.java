package com.nuhmercado.api.flyer.repository;

import com.nuhmercado.api.flyer.domain.FlyerImportItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlyerImportItemRepository extends JpaRepository<FlyerImportItem, UUID> {

    List<FlyerImportItem> findAllByFlyerImportIdOrderByLineNumberAsc(UUID flyerImportId);

    void deleteAllByFlyerImportId(UUID flyerImportId);
}
