package com.azure_openai_poc.demo.controller;

import com.azure_openai_poc.demo.model.DocumentEntity;
import com.azure_openai_poc.demo.repository.ChunkRepository;
import com.azure_openai_poc.demo.repository.ChunkRepository.Hit;
import com.azure_openai_poc.demo.repository.DocumentRepository;
import com.azure_openai_poc.demo.service.EmbeddingService;
import com.azure_openai_poc.demo.service.GPTService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.azure_openai_poc.demo.config.SessionInterceptor;
import org.springframework.web.bind.annotation.RequestAttribute;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private static final int TOP_K = 6;

    public record ChatRequest(List<UUID> documentIds, String question) {
    }

    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final EmbeddingService embeddings;
    private final GPTService gpt;

    public ChatController(DocumentRepository documents,
                          ChunkRepository chunks,
                          EmbeddingService embeddings,
                          GPTService gpt) {
        this.documents = documents;
        this.chunks = chunks;
        this.embeddings = embeddings;
        this.gpt = gpt;
    }

    @PostMapping
    public Map<String, Object> ask(
            @RequestBody ChatRequest request,
            @RequestAttribute(SessionInterceptor.ATTRIBUTE) UUID sessionId) {

        if (request.question() == null || request.question().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Question is required");
        }

        // 1. Which documents? The chosen ones, or all if none were chosen.
        //    Only documents of THIS session are ever considered.
        List<DocumentEntity> selected =
                (request.documentIds() == null || request.documentIds().isEmpty())
                        ? documents.findAllByOwnerId(sessionId)
                        : documents.findAllByIdInAndOwnerId(
                        request.documentIds(), sessionId);

        List<UUID> ids = selected.stream()
                .filter(d -> "READY".equals(d.getStatus()))
                .map(DocumentEntity::getId)
                .toList();

        if (ids.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "No ready documents to search");
        }

        // 2. Turn the question into a vector and find the closest chunks
        float[] queryVector =
                embeddings.embed(List.of(request.question())).get(0);

        List<Hit> hits = chunks.search(ids, queryVector, TOP_K);

        // 3. Build numbered excerpts for the AI
        StringBuilder context = new StringBuilder();
        List<Map<String, Object>> sources = new ArrayList<>();

        for (int i = 0; i < hits.size(); i++) {

            Hit hit = hits.get(i);

            context.append("[").append(i + 1).append("] (")
                    .append(hit.documentName()).append(", page ")
                    .append(hit.page()).append(")\n")
                    .append(hit.content()).append("\n\n");

            Map<String, Object> source = new LinkedHashMap<>();
            source.put("ref", i + 1);
            source.put("documentId", hit.documentId());
            source.put("document", hit.documentName());
            source.put("page", hit.page());
            source.put("snippet", hit.content());
            sources.add(source);
        }

        // 4. Ask the AI to answer from those excerpts only
        String answer =
                gpt.answerFromContext(context.toString(), request.question());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("answer", answer);
        response.put("sources", sources);
        return response;
    }
}