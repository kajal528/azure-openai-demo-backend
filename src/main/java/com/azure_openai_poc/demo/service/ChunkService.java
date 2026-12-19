package com.azure_openai_poc.demo.service;

import com.azure_openai_poc.demo.model.TextChunk;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChunkService {

    private static final int CHUNK_SIZE = 1000;   // characters
    private static final int OVERLAP = 150;       // shared with next chunk

    /**
     * Splits every page into overlapping chunks, remembering the page number.
     */
    public List<TextChunk> chunk(List<String> pages) {

        List<TextChunk> chunks = new ArrayList<>();
        int index = 0;

        for (int i = 0; i < pages.size(); i++) {

            String text = pages.get(i).replaceAll("\\s+", " ").trim();

            for (String piece : split(text)) {
                chunks.add(new TextChunk(i + 1, index++, piece));
            }
        }

        return chunks;
    }

    private List<String> split(String text) {

        List<String> pieces = new ArrayList<>();
        int start = 0;

        while (start < text.length()) {

            int end = Math.min(start + CHUNK_SIZE, text.length());

            // Prefer to cut at a space, not in the middle of a word
            if (end < text.length()) {
                int space = text.lastIndexOf(' ', end);
                if (space > start + CHUNK_SIZE / 2) {
                    end = space;
                }
            }

            pieces.add(text.substring(start, end).trim());

            if (end == text.length()) {
                break;
            }

            start = Math.max(end - OVERLAP, start + 1);
        }

        return pieces;
    }
}