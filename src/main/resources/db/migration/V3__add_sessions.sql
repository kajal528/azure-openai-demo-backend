-- One row per anonymous browser session. last_active is refreshed on every request.
CREATE TABLE sessions (
                          id          UUID PRIMARY KEY,
                          last_active TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Every document now belongs to a session
ALTER TABLE documents ADD COLUMN owner_id UUID;

CREATE INDEX idx_documents_owner ON documents (owner_id);
CREATE INDEX idx_sessions_last_active ON sessions (last_active);