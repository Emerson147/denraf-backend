-- V3: Modulo de notificaciones operativas persistentes y en tiempo real (SSE)

CREATE TABLE IF NOT EXISTS notificaciones (
    id UUID PRIMARY KEY,
    type VARCHAR(20) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    category VARCHAR(30) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(500) NOT NULL,
    icon VARCHAR(60),
    action_label VARCHAR(80),
    action_route VARCHAR(180),
    target_role VARCHAR(20) NOT NULL DEFAULT 'ALL',
    target_user_id UUID,
    dedupe_key VARCHAR(160),
    leida BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_notificaciones_created_at
    ON notificaciones (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_notificaciones_target_role
    ON notificaciones (target_role);

CREATE INDEX IF NOT EXISTS idx_notificaciones_dedupe_key
    ON notificaciones (dedupe_key);
