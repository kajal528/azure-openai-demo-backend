package com.azure_openai_poc.demo.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Repository
public class SessionRepository {

    private final JdbcTemplate jdbc;

    public SessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Creates the session on first use and refreshes "last active" every time.
     */
    public void touch(UUID id) {

        jdbc.update(
                "INSERT INTO sessions (id, last_active) VALUES (?, now()) "
                        + "ON CONFLICT (id) DO UPDATE SET last_active = now()",
                id);
    }

    /**
     * Sessions with no request for longer than "idle".
     */
    public List<UUID> findIdle(Duration idle) {

        return jdbc.queryForList(
                "SELECT id FROM sessions "
                        + "WHERE last_active < now() - (? * interval '1 second')",
                UUID.class,
                idle.toSeconds());
    }

    public void delete(UUID id) {

        jdbc.update("DELETE FROM sessions WHERE id = ?", id);
    }
}