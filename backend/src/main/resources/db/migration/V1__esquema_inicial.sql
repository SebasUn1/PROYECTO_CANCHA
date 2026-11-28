-- Esquema inicial, versionado con Flyway.
-- Regla: una migración ya aplicada NO se edita. Cada cambio va en un archivo nuevo
-- (V2__agregar_x.sql, V3__...). Hibernate solo valida (ddl-auto=validate).

CREATE TABLE users (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(255) NOT NULL,
    email          VARCHAR(255) NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL
);
