CREATE TABLE chunks (
                        id          UUID PRIMARY KEY,
                        document_id UUID    NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
                        page        INTEGER NOT NULL,
                        chunk_index INTEGER NOT NULL,
                        content     TEXT    NOT NULL,
                        embedding   REAL[]  NOT NULL
);

CREATE INDEX idx_chunks_document ON chunks (document_id);