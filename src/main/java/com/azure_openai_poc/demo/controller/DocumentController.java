package com.azure_openai_poc.demo.controller;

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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    @Autowired
    private StorageService blobService;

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
        try (java.io.InputStream in = file.getInputStream()) {
            if (in.read(head) < 4
                    || !new String(head, java.nio.charset.StandardCharsets.US_ASCII)
                    .equals("%PDF")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Only PDF files are allowed");
            }
        }

        if (blobService.listFiles().size() >= maxDocuments) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limit reached: delete a document first (max "
                            + maxDocuments + ")");
        }
    }

    @DeleteMapping("/{fileName}")
    public void delete(@PathVariable String fileName) {
        blobService.delete(fileName);
    }




    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, String> upload (
            @RequestParam("file") MultipartFile file
    ) throws Exception{
        validate(file);
        try {

            // Upload file to Azure Blob Storage
            String url =
                    blobService.upload(file);

            // Extract PDF text
            String text =
                    pdfService.extract(
                            file.getBytes()
                    );

            // Generate AI summary
            String summary =
                    gptService.summarize(text);

            // Response
            Map<String, String> response =
                    new HashMap<>();

            response.put("url", url);
            response.put("summary", summary);
            // Use this value for /ask and DELETE
            response.put("fileName", url);
            response.put("displayName", file.getOriginalFilename());

            return response;

        } catch (Exception e) {

            e.printStackTrace();

            throw new RuntimeException(
                    "Failed to upload document: "
                            + e.getMessage()
            );
        }
    }

    @GetMapping
    public List<Map<String, String>> files() {

        return blobService.listFiles();
    }

    @PostMapping("/ask")
    public String ask(
            @RequestParam String fileName,
            @RequestParam String question
    ) {

        try {

            // Download file from blob storage
            byte[] file =
                    blobService.download(fileName);

            // Extract text from PDF
            String text =
                    pdfService.extract(file);

            // Ask AI
            return gptService.askQuestion(
                    text,
                    question
            );

        } catch (Exception e) {

            e.printStackTrace();

            throw new RuntimeException(
                    "Failed to process AI question: "
                            + e.getMessage()
            );
        }
    }
}