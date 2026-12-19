CREATE TABLE documents (
                           id            UUID PRIMARY KEY,
                           original_name VARCHAR(255) NOT NULL,
                           storage_key   VARCHAR(400) NOT NULL,
                           size_bytes    BIGINT       NOT NULL,
                           status        VARCHAR(20)  NOT NULL,
                           summary       TEXT,
                           created_at    TIMESTAMP    NOT NULL DEFAULT now()
);