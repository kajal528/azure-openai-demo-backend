package com.azure_openai_poc.demo.service;


import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface StorageService {
    String upload(MultipartFile file) throws Exception;

    List<Map<String, String>> listFiles();

    byte[] download(String fileName);

    void delete(String fileName);
}
