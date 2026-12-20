package com.azure_openai_poc.demo.service;

import com.azure_openai_poc.demo.model.DocumentEntity;
import com.azure_openai_poc.demo.repository.DocumentRepository;
import com.azure_openai_poc.demo.repository.SessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Deletes the documents of sessions that have been idle for too long.
 */
@Service
public class SessionCleanupService {

    private static final Logger log =
            LoggerFactory.getLogger(SessionCleanupService.class);

    private final SessionRepository sessions;
    private final DocumentRepository documents;
    private final StorageService storage;

    // How long a session may be idle before its documents are deleted
    @Value("${app.session.ttl:30m}")
    private Duration ttl;

    public SessionCleanupService(SessionRepository sessions,
                                 DocumentRepository documents,
                                 StorageService storage) {
        this.sessions = sessions;
        this.documents = documents;
        this.storage = storage;
    }

    // How often the job runs
    @Scheduled(
            fixedDelayString = "${app.session.cleanup-interval:5m}",
            initialDelayString = "${app.session.cleanup-interval:5m}")
    public void cleanup() {

        // 1. Idle sessions: delete their documents, then the session
        for (UUID sessionId : sessions.findIdle(ttl)) {

            if (deleteAll(documents.findAllByOwnerId(sessionId))) {
                sessions.delete(sessionId);
                log.info("Removed idle session {}", sessionId);
            }
        }

        // 2. Documents that belong to no known session (older data)
        deleteAll(documents.findOrphans());
    }

    // Returns true only if everything was deleted (otherwise retry next run)
    private boolean deleteAll(List<DocumentEntity> docs) {

        boolean allDeleted = true;

        for (DocumentEntity doc : docs) {
            try {
                storage.delete(doc.getStorageKey());
                documents.delete(doc);      // chunks go with it (CASCADE)
            } catch (Exception e) {
                allDeleted = false;
                log.warn("Could not delete document {}", doc.getId(), e);
            }
        }

        return allDeleted;
    }
}