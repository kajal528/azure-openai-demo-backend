package com.azure_openai_poc.demo.service;

import com.openai.client.OpenAIClient;
import com.openai.models.embeddings.CreateEmbeddingResponse;
import com.openai.models.embeddings.EmbeddingCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class EmbeddingService {

    private static final int BATCH_SIZE = 64;

    private final OpenAIClient client;

    @Value("${openai.embedding-model:text-embedding-3-small}")
    private String model;

    public EmbeddingService(OpenAIClient client) {
        this.client = client;
    }

    /**
     * Turns each text into a vector of numbers that captures its meaning.
     */
    public List<float[]> embed(List<String> texts) {

        List<float[]> vectors = new ArrayList<>();

        for (int i = 0; i < texts.size(); i += BATCH_SIZE) {

            List<String> batch =
                    texts.subList(i, Math.min(i + BATCH_SIZE, texts.size()));

            EmbeddingCreateParams params =
                    EmbeddingCreateParams.builder()
                            .model(model)
                            .inputOfArrayOfStrings(batch)
                            .build();

            CreateEmbeddingResponse response =
                    client.embeddings().create(params);

            response.data().forEach(e -> {
                List<Double> values = e.embedding();
                float[] vector = new float[values.size()];
                for (int j = 0; j < vector.length; j++) {
                    vector[j] = values.get(j).floatValue();
                }
                vectors.add(vector);
            });
        }

        return vectors;
    }
}