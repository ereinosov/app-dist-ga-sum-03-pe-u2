
CREATE TABLE IF NOT EXISTS inspecciones (
    inspeccion_id UUID PRIMARY KEY,
    turno_id BIGINT NOT NULL,
    autorizacion_id UUID NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'INICIADA',
    idempotency_key VARCHAR(128) NOT NULL,

    CONSTRAINT uq_inspecciones_turno UNIQUE (turno_id),
    CONSTRAINT uq_inspecciones_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT chk_inspecciones_turno CHECK (turno_id >= 1),
    CONSTRAINT chk_inspecciones_estado CHECK (estado IN (
        'INICIADA',
        'EN_EJECUCION',
        'FINALIZADA'
    )),
    CONSTRAINT chk_inspecciones_idempotency_key CHECK (idempotency_key ~ '^[A-Za-z0-9._-]+$')
);
