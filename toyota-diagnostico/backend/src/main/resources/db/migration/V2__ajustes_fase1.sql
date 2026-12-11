-- V2: ajustes según la especificación completa

-- Feedback técnico (RF-08): utilidad 1-5, confirmación de resolución, corrección propuesta.
-- La tabla está vacía en este punto, por eso se recrea.
DROP TABLE feedback;
CREATE TABLE feedback (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id             UUID        NOT NULL REFERENCES technical_cases(id),
    author_id           UUID        NOT NULL REFERENCES users(id),
    rating              SMALLINT    NOT NULL,
    resolved            BOOLEAN     NOT NULL,
    proposed_correction VARCHAR(2000),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_feedback_rating CHECK (rating BETWEEN 1 AND 5)
);
CREATE INDEX ix_feedback_case ON feedback(case_id);

-- Metadatos documentales completos (sección 11.7)
ALTER TABLE documents
    ADD COLUMN manufacturer     VARCHAR(160),
    ADD COLUMN compatible_model VARCHAR(160),
    ADD COLUMN language         VARCHAR(10) NOT NULL DEFAULT 'es',
    ADD COLUMN effective_date   DATE,
    ADD COLUMN expiry_date      DATE,
    ADD COLUMN provenance       VARCHAR(255);
ALTER TABLE documents ADD CONSTRAINT ck_doc_dates
    CHECK (expiry_date IS NULL OR effective_date IS NULL OR expiry_date >= effective_date);

-- Auditoría: entidad afectada, varios roles por actor y hash como VARCHAR
ALTER TABLE audit_events
    ALTER COLUMN role TYPE VARCHAR(200),
    ALTER COLUMN payload_hash TYPE VARCHAR(64),
    ADD COLUMN entity_type VARCHAR(60),
    ADD COLUMN entity_id   VARCHAR(64);
CREATE INDEX ix_audit_entity ON audit_events(entity_type, entity_id);

ALTER TABLE attachments       ALTER COLUMN sha256       TYPE VARCHAR(64);
ALTER TABLE idempotency_keys  ALTER COLUMN payload_hash TYPE VARCHAR(64);

-- Cierre de sesión real: tokens revocados (por jti)
CREATE TABLE revoked_tokens (
    jti        UUID PRIMARY KEY,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_revoked_expires ON revoked_tokens(expires_at);
