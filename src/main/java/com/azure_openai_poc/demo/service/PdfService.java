package com.azure_openai_poc.demo.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PdfService {

    /**
     * Returns the text of each page. Index 0 = page 1.
     */
    public List<String> extractPages(byte[] bytes) throws Exception {

        List<String> pages = new ArrayList<>();

        try (PDDocument document = PDDocument.load(bytes)) {

            PDFTextStripper stripper = new PDFTextStripper();

            for (int page = 1; page <= document.getNumberOfPages(); page++) {

                stripper.setStartPage(page);
                stripper.setEndPage(page);

                pages.add(stripper.getText(document));
            }
        }

        return pages;
    }
}