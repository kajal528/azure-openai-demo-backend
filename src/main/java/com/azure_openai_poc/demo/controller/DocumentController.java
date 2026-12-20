package com.azure_openai_poc.demo.controller;

import com.azure_openai_poc.demo.model.DocumentEntity;
import com.azure_openai_poc.demo.model.TextChunk;
import com.azure_openai_poc.demo.repository.ChunkRepository;
import com.azure_openai_poc.demo.repository.DocumentRepository;
import com.azure_openai_poc.demo.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.azure_openai_poc.demo.config.SessionInterceptor;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    @Autowired
    private StorageService storage;

    @Autowired
    private DocumentRepository documents;

    @Autowired
    private PdfService pdfService;

    @Autowired
    private GPTService gptService;

    @Autowired
    private ChunkRepository chunkRepository;

    @Autowired
    private ChunkService chunkService;

    @Autowired
    private EmbeddingService embeddingService;

    @Value("${app.max-documents:10}")
    private int maxDocuments;

    // Documents allowed in total, across all sessions (protects the server)
    @Value("${app.max-total-documents:100}")
    private int maxTotalDocuments;

    @Value("${app.max-file-bytes:20971520}")
    private long maxFileBytes;

    private void validate(MultipartFile file, UUID sessionId) throws Exception {

        if (file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "File is empty");
        }

        if (file.getSize() > maxFileBytes) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "File is too large");
        }

        // A real PDF starts with the bytes "%PDF"
        byte[] head = new byte[4];
        try (InputStream in = file.getInputStream()) {
            if (in.read(head) < 4
                    || !new String(head, StandardCharsets.US_ASCII)
                    .equals("%PDF")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Only PDF files are allowed");
            }
        }

        if (documents.count() >= maxTotalDocuments) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The service is busy right now. Please try again later.");
        }

        if (documents.countByOwnerId(sessionId) >= maxDocuments) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limit reached: delete a document first (max "
                            + maxDocuments + ")");
        }
    }

    private Map<String, Object> toJson(DocumentEntity d) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", d.getId());
        map.put("name", d.getOriginalName());
        map.put("sizeBytes", d.getSizeBytes());
        map.put("status", d.getStatus());
        map.put("summary", d.getSummary());
        map.put("createdAt", d.getCreatedAt());
        return map;
    }

    // Only finds the document if it belongs to this session
    private DocumentEntity find(UUID id, UUID sessionId) {

        return documents.findByIdAndOwnerId(id, sessionId).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Document not found"));
    }

    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file, @RequestAttribute(SessionInterceptor.ATTRIBUTE) UUID sessionId
    ) throws Exception {

        validate(file, sessionId);

        // 1. Save the file and a database row
        DocumentEntity doc = new DocumentEntity();
        doc.setId(UUID.randomUUID());
        doc.setOwnerId(sessionId);
        doc.setOriginalName(file.getOriginalFilename());
        doc.setSizeBytes(file.getSize());
        doc.setStorageKey(storage.upload(file));
        doc.setStatus("PROCESSING");
        documents.save(doc);

        // 2. Read the PDF, summarize it, split it into chunks and index them
        try {

            List<String> pages = pdfService.extractPages(file.getBytes());

            List<TextChunk> chunks = chunkService.chunk(pages);

            if (chunks.isEmpty()) {
                // No text found, e.g. a scanned PDF
                throw new IllegalStateException("No readable text in PDF");
            }

            doc.setSummary(gptService.summarize(String.join("\n", pages)));

            List<float[]> vectors = embeddingService.embed(
                    chunks.stream().map(TextChunk::content).toList());

            chunkRepository.saveAll(doc.getId(), chunks, vectors);

            doc.setStatus("READY");

        } catch (Exception e) {

            e.printStackTrace();
            chunkRepository.deleteByDocument(doc.getId());
            doc.setStatus("FAILED");
        }

        documents.save(doc);

        return toJson(doc);
    }

    @GetMapping
    public List<Map<String, Object>> list(@RequestAttribute(SessionInterceptor.ATTRIBUTE) UUID sessionId) {

        return documents.findAllByOwnerIdOrderByCreatedAtDesc(sessionId)
                .stream()
                .map(this::toJson)
                .toList();
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id, @RequestAttribute(SessionInterceptor.ATTRIBUTE) UUID sessionId) {

        DocumentEntity doc = find(id, sessionId);

        storage.delete(doc.getStorageKey());
        documents.delete(doc);
    }

}