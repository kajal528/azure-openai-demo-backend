package com.azure_openai_poc.demo.repository;

import com.azure_openai_poc.demo.model.DocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    List<DocumentEntity> findAllByOrderByCreatedAtDesc();
}