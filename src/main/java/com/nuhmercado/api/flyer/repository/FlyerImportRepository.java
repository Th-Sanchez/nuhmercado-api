package com.nuhmercado.api.flyer.repository;

import com.nuhmercado.api.flyer.domain.FlyerImport;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlyerImportRepository extends JpaRepository<FlyerImport, UUID> {

    Optional<FlyerImport> findByIdAndUserId(UUID id, UUID userId);
}
