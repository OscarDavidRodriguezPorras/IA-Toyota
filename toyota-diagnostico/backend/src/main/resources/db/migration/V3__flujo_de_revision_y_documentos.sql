-- V3: dictámenes técnicos, solicitudes de reapertura

-- Dictamen técnico: inmutable una vez registrado
CREATE TABLE technical_opinions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id    UUID          NOT NULL REFERENCES technical_cases(id),
    author_id  UUID          NOT NULL REFERENCES users(id),
    content    VARCHAR(4000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_opinion_content CHECK (char_length(btrim(content)) >= 20)
);
CREATE INDEX ix_opinions_case ON technical_opinions(case_id, created_at);

CREATE FUNCTION fn_opinions_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'technical_opinions es inmutable: no se permite %', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tg_opinions_immutable
    BEFORE UPDATE OR DELETE ON technical_opinions
    FOR EACH ROW EXECUTE FUNCTION fn_opinions_immutable();

-- Reapertura: la solicita un especialista (justificada) y la aprueba un supervisor
CREATE TABLE reopen_requests (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_id       UUID          NOT NULL REFERENCES technical_cases(id),
    requested_by  UUID          NOT NULL REFERENCES users(id),
    justification VARCHAR(1000) NOT NULL,
    status        VARCHAR(12)   NOT NULL DEFAULT 'PENDIENTE',
    decided_by    UUID REFERENCES users(id),
    decision_note VARCHAR(1000),
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    decided_at    TIMESTAMPTZ,
    CONSTRAINT ck_reopen_status CHECK (status IN ('PENDIENTE', 'APROBADA', 'RECHAZADA')),
    CONSTRAINT ck_reopen_decision CHECK (
        (status = 'PENDIENTE' AND decided_by IS NULL AND decided_at IS NULL)
        OR (status <> 'PENDIENTE' AND decided_by IS NOT NULL AND decided_at IS NOT NULL))
);
CREATE UNIQUE INDEX ux_reopen_one_pending ON reopen_requests(case_id) WHERE status = 'PENDIENTE';
CREATE INDEX ix_reopen_case ON reopen_requests(case_id, created_at);
