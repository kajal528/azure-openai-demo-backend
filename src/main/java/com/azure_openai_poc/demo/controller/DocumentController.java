package com.azure_openai_poc.demo.controller;

import com.azure_openai_poc.demo.model.DocumentEntity;
import com.azure_openai_poc.demo.repository.DocumentRepository;
import com.azure_openai_poc.demo.service.GPTService;
import com.azure_openai_poc.demo.service.PdfService;
import com.azure_openai_poc.demo.service.StorageService;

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

    @Value("${app.max-documents:10}")
    private int maxDocuments;

    @Value("${app.max-file-bytes:20971520}")
    private long maxFileBytes;

    private void validate(MultipartFile file) throws Exception {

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

        if (documents.count() >= maxDocuments) {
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

    private DocumentEntity find(UUID id) {

        return documents.findById(id).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Document not found"));
    }

    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file
    ) throws Exception {

        validate(file);

        // 1. Save the file and a database row
        DocumentEntity doc = new DocumentEntity();
        doc.setId(UUID.randomUUID());
        doc.setOriginalName(file.getOriginalFilename());
        doc.setSizeBytes(file.getSize());
        doc.setStorageKey(storage.upload(file));
        doc.setStatus("PROCESSING");
        documents.save(doc);

        // 2. Read the PDF and ask the AI for a summary
        try {

            String text = pdfService.extract(file.getBytes());

            doc.setSummary(gptService.summarize(text));
            doc.setStatus("READY");

        } catch (Exception e) {

            e.printStackTrace();
            doc.setStatus("FAILED");
        }

        documents.save(doc);

        return toJson(doc);
    }

    @GetMapping
    public List<Map<String, Object>> list() {

        return documents.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toJson)
                .toList();
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {

        DocumentEntity doc = find(id);

        storage.delete(doc.getStorageKey());
        documents.delete(doc);
    }

    @PostMapping("/{id}/ask")
    public String ask(
            @PathVariable UUID id,
            @RequestParam String question
    ) throws Exception {

        DocumentEntity doc = find(id);

        byte[] file = storage.download(doc.getStorageKey());

        String text = pdfService.extract(file);

        return gptService.askQuestion(text, question);
    }
}