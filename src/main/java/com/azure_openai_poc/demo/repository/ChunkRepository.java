package com.azure_openai_poc.demo.repository;

import com.azure_openai_poc.demo.model.TextChunk;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Repository
public class ChunkRepository {

    public record Hit(UUID documentId, String documentName,
                      int page, String content, double score) {
    }

    private final JdbcTemplate jdbc;

    public ChunkRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveAll(UUID documentId,
                        List<TextChunk> chunks,
                        List<float[]> vectors) {

        jdbc.batchUpdate(
                "INSERT INTO chunks "
                        + "(id, document_id, page, chunk_index, content, embedding) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                new BatchPreparedStatementSetter() {

                    @Override
                    public void setValues(PreparedStatement ps, int i)
                            throws SQLException {

                        TextChunk chunk = chunks.get(i);

                        ps.setObject(1, UUID.randomUUID());
                        ps.setObject(2, documentId);
                        ps.setInt(3, chunk.page());
                        ps.setInt(4, chunk.index());
                        ps.setString(5, chunk.content());
                        ps.setArray(6, ps.getConnection()
                                .createArrayOf("float4", box(vectors.get(i))));
                    }

                    @Override
                    public int getBatchSize() {
                        return chunks.size();
                    }
                });
    }

    public void deleteByDocument(UUID documentId) {

        jdbc.update("DELETE FROM chunks WHERE document_id = ?", documentId);
    }

    /**
     * Finds the chunks (from the chosen documents) closest in meaning
     * to the question vector.
     */
    public List<Hit> search(List<UUID> documentIds, float[] query, int topK) {

        List<Hit> hits = jdbc.query(con -> {

            PreparedStatement ps = con.prepareStatement(
                    "SELECT c.document_id, d.original_name, c.page, "
                            + "c.content, c.embedding "
                            + "FROM chunks c JOIN documents d "
                            + "ON d.id = c.document_id "
                            + "WHERE c.document_id = ANY (?)");

            ps.setArray(1, con.createArrayOf(
                    "uuid", documentIds.toArray(new UUID[0])));

            return ps;

        }, (rs, row) -> {

            Float[] stored = (Float[]) rs.getArray("embedding").getArray();

            return new Hit(
                    rs.getObject("document_id", UUID.class),
                    rs.getString("original_name"),
                    rs.getInt("page"),
                    rs.getString("content"),
                    cosine(query, stored));
        });

        List<Hit> sorted = new ArrayList<>(hits);
        sorted.sort(Comparator.comparingDouble(Hit::score).reversed());

        return sorted.subList(0, Math.min(topK, sorted.size()));
    }

    // 1.0 = same meaning, 0 = unrelated
    private double cosine(float[] a, Float[] b) {

        double dot = 0, normA = 0, normB = 0;

        for (int i = 0; i < a.length && i < b.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        return (normA == 0 || normB == 0)
                ? 0
                : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private Float[] box(float[] values) {

        Float[] boxed = new Float[values.length];
        for (int i = 0; i < values.length; i++) {
            boxed[i] = values[i];
        }
        return boxed;
    }
}