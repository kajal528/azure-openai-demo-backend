package com.azure_openai_poc.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Stream;

@Service
public class LocalDiskStorageService implements StorageService {
    private final Path root;

    public LocalDiskStorageService(
            @Value("${app.storage.path:./uploads}") String storagePath
    ) throws IOException {
        this.root = Paths.get(storagePath).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    private Path resolve(String fileName) {
        String cleanName = Paths.get(fileName).getFileName().toString();
        Path target = root.resolve(cleanName).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file name");
        }
        return target;
    }
    @Override
    public String upload(MultipartFile file) throws Exception {
        // Safe, unique name: "<uuid>_<original name>"
        String original = Paths.get(file.getOriginalFilename())
                .getFileName().toString()
                .replaceAll("[^A-Za-z0-9._-]", "_");
        String key = UUID.randomUUID() + "_" + original;

        Path target = resolve(key);
        Files.copy(file.getInputStream(), target);
        return key;
    }



    @Override
    public List<Map<String, String>> listFiles() {
        List<Map<String, String>> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(root)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                Map<String, String> map = new HashMap<>();
                map.put("name", p.getFileName().toString());
                map.put("url", p.getFileName().toString());
                map.put("displayName", displayName(p.getFileName().toString()));
                files.add(map);
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return files;
    }

    @Override
    public byte[] download(String fileName) {
        try {
            return Files.readAllBytes(resolve(fileName));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String fileName) {
        try {
            Files.deleteIfExists(resolve(fileName));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
    // Removes the "<uuid>_" prefix (36 chars + underscore) for showing to users.
    private String displayName(String key) {
        return key.length() > 37 ? key.substring(37) : key;
    }

}
