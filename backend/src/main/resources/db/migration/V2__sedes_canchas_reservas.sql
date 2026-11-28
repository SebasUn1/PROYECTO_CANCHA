-- Sedes, canchas y reservas. Sin pagos: la reserva solo aparta el horario y el
-- precio se cobra en el local. Las columnas numéricas son INTEGER (no SMALLINT)
-- porque Hibernate valida el esquema y espera int/INTEGER para un `int` de Java.

CREATE TABLE sedes (
    id             BIGSERIAL PRIMARY KEY,
    slug           VARCHAR(60)  NOT NULL UNIQUE,
    nombre         VARCHAR(120) NOT NULL,
    distrito       VARCHAR(80)  NOT NULL,
    direccion      VARCHAR(200) NOT NULL,
    referencia     VARCHAR(200),
    telefono       VARCHAR(30),
    descripcion    VARCHAR(500),
    -- Lista separada por comas ("Vestuarios,Estacionamiento"): para un catálogo
    -- tan chico es más simple que una tabla aparte; se normaliza si crece.
    servicios      VARCHAR(300) NOT NULL DEFAULT '',
    -- Horas enteras de atención: se puede reservar desde hora_apertura hasta
    -- hora_cierre - 1 (con cierre 24, el último turno empieza a las 23:00).
    hora_apertura  INTEGER NOT NULL,
    hora_cierre    INTEGER NOT NULL,
    -- Desde esta hora (inclusive) rige el precio de noche (luz artificial).
    hora_noche     INTEGER NOT NULL DEFAULT 18,
    activa         BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_sedes_horario CHECK (
        hora_apertura >= 0 AND hora_cierre <= 24 AND hora_apertura < hora_cierre
    )
);

CREATE TABLE canchas (
    id            BIGSERIAL PRIMARY KEY,
    sede_id       BIGINT       NOT NULL REFERENCES sedes (id),
    nombre        VARCHAR(80)  NOT NULL,
    tipo          VARCHAR(10)  NOT NULL,
    techada       BOOLEAN      NOT NULL DEFAULT FALSE,
    precio_dia    NUMERIC(8,2) NOT NULL,
    precio_noche  NUMERIC(8,2) NOT NULL,
    activa        BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_canchas_tipo CHECK (tipo IN ('F5', 'F6', 'F7')),
    CONSTRAINT ck_canchas_precios CHECK (precio_dia >= 0 AND precio_noche >= 0)
);

CREATE INDEX ix_canchas_sede ON canchas (sede_id);

CREATE TABLE reservas (
    id          BIGSERIAL PRIMARY KEY,
    cancha_id   BIGINT       NOT NULL REFERENCES canchas (id),
    user_id     BIGINT       NOT NULL REFERENCES users (id),
    fecha       DATE         NOT NULL,
    hora        INTEGER      NOT NULL,
    -- Precio de ese turno al momento de reservar: si el local cambia sus tarifas,
    -- las reservas ya hechas conservan el precio que se le mostró a la persona.
    precio      NUMERIC(8,2) NOT NULL,
    estado      VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_reservas_hora CHECK (hora BETWEEN 0 AND 23),
    CONSTRAINT ck_reservas_estado CHECK (estado IN ('CONFIRMADA', 'CANCELADA'))
);

-- Lo que evita el doble agendamiento: un solo turno CONFIRMADO por cancha, fecha y
-- hora. Es parcial para que una reserva cancelada libere el horario sin borrarse.
-- La garantía vive en la base y no en el código, porque dos personas pueden apretar
-- "Reservar" a la vez y solo la base las ordena de verdad.
CREATE UNIQUE INDEX ux_reservas_turno_confirmado
    ON reservas (cancha_id, fecha, hora)
    WHERE estado = 'CONFIRMADA';

CREATE INDEX ix_reservas_user ON reservas (user_id, fecha);
CREATE INDEX ix_reservas_fecha ON reservas (fecha);
