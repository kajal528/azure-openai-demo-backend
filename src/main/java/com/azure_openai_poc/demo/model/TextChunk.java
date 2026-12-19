package com.azure_openai_poc.demo.model;

/** A piece of text from one PDF page. */
public record TextChunk(int page, int index, String content) {
}