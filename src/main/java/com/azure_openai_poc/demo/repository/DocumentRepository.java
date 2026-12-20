package com.azure_openai_poc.demo.repository;

import com.azure_openai_poc.demo.model.DocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    List<DocumentEntity> findAllByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    List<DocumentEntity> findAllByOwnerId(UUID ownerId);

    List<DocumentEntity> findAllByIdInAndOwnerId(Collection<UUID> ids, UUID ownerId);

    Optional<DocumentEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    long countByOwnerId(UUID ownerId);

    // Documents without an owner, or whose session no longer exists
    @Query(value = "SELECT * FROM documents WHERE owner_id IS NULL "
            + "OR owner_id NOT IN (SELECT id FROM sessions)",
            nativeQuery = true)
    List<DocumentEntity> findOrphans();
}