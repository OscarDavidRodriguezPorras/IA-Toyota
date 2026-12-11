-- =========================================================
-- V1: esquema base de la Fase 1
-- =========================================================

-- ---------- Usuarios y permisos ----------
CREATE TABLE roles (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255)
);

INSERT INTO roles (name, description) VALUES
 ('TECNICO_MANTENIMIENTO',   'Crea y consulta incidencias de su planta autorizada'),
 ('ESPECIALISTA_TECNICO',    'Revisa casos escalados y emite dictámenes'),
 ('SUPERVISOR_PLANTA',       'Supervisa incidencias y métricas de su planta'),
 ('ADMINISTRADOR_DOCUMENTAL','Administra metadatos documentales'),
 ('ADMINISTRADOR_PLATAFORMA','Administra usuarios, plantas, líneas y activos'),
 ('AUDITOR_SEGURIDAD',       'Consulta auditoría en solo lectura');

CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username      VARCHAR(80)  NOT NULL UNIQUE,
    email         VARCHAR(160) NOT NULL UNIQUE,
    full_name     VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id),
    PRIMARY KEY (user_id, role_id)
);

-- ---------- Estructura industrial ----------
CREATE TABLE plants (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code       VARCHAR(30)  NOT NULL UNIQUE,
    name       VARCHAR(160) NOT NULL,
    location   VARCHAR(255),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE production_lines (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plant_id   UUID         NOT NULL REFERENCES plants(id),
    code       VARCHAR(30)  NOT NULL,
    name       VARCHAR(160) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (plant_id, code),
    UNIQUE (id, plant_id)
);

CREATE TABLE assets (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plant_id         UUID         NOT NULL,
    line_id          UUID         NOT NULL,
    code             VARCHAR(40)  NOT NULL,
    name             VARCHAR(160) NOT NULL,
    equipment_family VARCHAR(120) NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (plant_id, code),
    UNIQUE (id, line_id, plant_id),
    -- el activo solo puede pertenecer a una línea de SU planta
    FOREIGN KEY (line_id, plant_id) REFERENCES production_lines(id, plant_id)
);

CREATE TABLE user_plants (
    user_id  UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    plant_id UUID NOT NULL REFERENCES plants(id),
    PRIMARY KEY (user_id, plant_id)
);

-- Restricción opcional por activo: si un usuario tiene filas aquí,
-- solo puede operar sobre esos activos dentro de sus plantas.
CREATE TABLE user_assets (
    user_id  UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    asset_id UUID NOT NULL REFERENCES assets(id),
    PRIMARY KEY (user_id, asset_id)
);

-- ---------- Incidencias ----------
-- Contador anual para el código MTTO-AAAA-NNNNNN (incremento atómico)
CREATE TABLE case_counters (
    year       INT PRIMARY KEY,
    last_value BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE technical_cases (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    public_code         VARCHAR(20)  NOT NULL UNIQUE,
    reporter_id         UUID         NOT NULL REFERENCES users(id),
    plant_id            UUID         NOT NULL,
    line_id             UUID         NOT NULL,
    asset_id            UUID         NOT NULL,
    equipment_family    VARCHAR(120) NOT NULL,
    symptoms            TEXT         NOT NULL,
    operational_context TEXT,
    category            VARCHAR(80),
    subcategory         VARCHAR(80),
    risk_level          VARCHAR(20),
    status              VARCHAR(20)  NOT NULL DEFAULT 'RECIBIDO',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_case_code_format CHECK (public_code ~ '^MTTO-[0-9]{4}-[0-9]{6}$'),
    CONSTRAINT ck_case_symptoms_len CHECK (char_length(symptoms) BETWEEN 15 AND 4000),
    CONSTRAINT ck_case_risk CHECK (risk_level IS NULL OR risk_level IN ('BAJO','MEDIO','ALTO','CRITICO')),
    CONSTRAINT ck_case_status CHECK (status IN (
        'RECIBIDO','CLASIFICADO','EN_BUSQUEDA','RESPUESTA_LISTA','SIN_EVIDENCIA',
        'ESCALADO','EN_REVISION','IA_PENDIENTE','RESUELTO','CERRADO')),
    -- planta, línea y activo siempre consistentes entre sí
    FOREIGN KEY (asset_id, line_id, plant_id) REFERENCES assets(id, line_id, plant_id)
);
CREATE INDEX ix_cases_plant_status ON technical_cases(plant_id, status);
CREATE INDEX ix_cases_reporter     ON technical_cases(reporter_id);
CREATE INDEX ix_cases_asset        ON technical_cases(asset_id);
CREATE INDEX ix_cases_created      ON technical_cases(created_at DESC);

-- Historial de transiciones (actor, fecha UTC, motivo)
CREATE TABLE case_state_history (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id     UUID        NOT NULL REFERENCES technical_cases(id),
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    actor_id    UUID        NOT NULL REFERENCES users(id),
    reason      VARCHAR(1000) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_state_history_case ON case_state_history(case_id, created_at);

CREATE TABLE case_assignments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id     UUID        NOT NULL REFERENCES technical_cases(id),
    assignee_id UUID        NOT NULL REFERENCES users(id),
    assigned_by UUID        NOT NULL REFERENCES users(id),
    active      BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_case_one_active_assignment ON case_assignments(case_id) WHERE active;

CREATE TABLE attachments (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id      UUID         NOT NULL REFERENCES technical_cases(id),
    file_name    VARCHAR(255) NOT NULL,
    mime_type    VARCHAR(100) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    sha256       CHAR(64)     NOT NULL,
    storage_path VARCHAR(500) NOT NULL,
    uploaded_by  UUID         NOT NULL REFERENCES users(id),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_att_mime CHECK (mime_type IN ('application/pdf','image/jpeg','image/png')),
    CONSTRAINT ck_att_size CHECK (size_bytes > 0 AND size_bytes <= 10485760)
);
CREATE INDEX ix_attachments_case ON attachments(case_id);

-- Máximo 3 adjuntos por incidencia, también garantizado en la base de datos
CREATE FUNCTION fn_limit_attachments() RETURNS trigger AS $$
BEGIN
    PERFORM 1 FROM technical_cases WHERE id = NEW.case_id FOR UPDATE;
    IF (SELECT count(*) FROM attachments WHERE case_id = NEW.case_id) >= 3 THEN
        RAISE EXCEPTION 'Una incidencia admite como máximo 3 adjuntos';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tg_limit_attachments BEFORE INSERT ON attachments
    FOR EACH ROW EXECUTE FUNCTION fn_limit_attachments();

CREATE TABLE feedback (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id    UUID        NOT NULL REFERENCES technical_cases(id),
    author_id  UUID        NOT NULL REFERENCES users(id),
    helpful    BOOLEAN     NOT NULL,
    comment    VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_feedback_case ON feedback(case_id);

-- ---------- Idempotencia (RF-02) ----------
CREATE TABLE idempotency_keys (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID         NOT NULL REFERENCES users(id),
    key_value    VARCHAR(120) NOT NULL,
    payload_hash CHAR(64)     NOT NULL,
    case_id      UUID         REFERENCES technical_cases(id),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (user_id, key_value)
);

-- ---------- Documentación (solo metadatos en esta fase) ----------
CREATE TABLE documents (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code            VARCHAR(60)  NOT NULL UNIQUE,
    title           VARCHAR(255) NOT NULL,
    doc_type        VARCHAR(60)  NOT NULL,
    plant_id        UUID REFERENCES plants(id),
    equipment_family VARCHAR(120),
    status          VARCHAR(20)  NOT NULL DEFAULT 'BORRADOR',
    current_version INT          NOT NULL DEFAULT 1,
    created_by      UUID         NOT NULL REFERENCES users(id),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_doc_status CHECK (status IN ('BORRADOR','EN_REVISION','VIGENTE','OBSOLETO'))
);
CREATE INDEX ix_documents_plant_status ON documents(plant_id, status);

CREATE TABLE document_versions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id UUID        NOT NULL REFERENCES documents(id),
    version     INT         NOT NULL,
    change_note VARCHAR(500),
    created_by  UUID        NOT NULL REFERENCES users(id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (document_id, version)
);

-- ---------- Auditoría (append-only) ----------
CREATE TABLE audit_events (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id       UUID,
    role           VARCHAR(50),
    event_type     VARCHAR(80) NOT NULL,
    timestamp_utc  TIMESTAMPTZ NOT NULL DEFAULT now(),
    correlation_id VARCHAR(64) NOT NULL,
    payload_hash   CHAR(64)    NOT NULL
);
CREATE INDEX ix_audit_time  ON audit_events(timestamp_utc DESC);
CREATE INDEX ix_audit_actor ON audit_events(actor_id);
CREATE INDEX ix_audit_type  ON audit_events(event_type);

CREATE FUNCTION fn_audit_append_only() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_events es append-only: no se permite %', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tg_audit_no_update_delete
    BEFORE UPDATE OR DELETE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION fn_audit_append_only();

CREATE TRIGGER tg_audit_no_truncate
    BEFORE TRUNCATE ON audit_events
    FOR EACH STATEMENT EXECUTE FUNCTION fn_audit_append_only();
