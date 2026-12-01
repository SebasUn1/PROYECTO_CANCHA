-- Pago por comprobante: una reserva de la web nace PENDIENTE y el cliente tiene un plazo
-- (120 min por defecto) para mandar su comprobante por WhatsApp. Cuando el administrador lo
-- verifica pasa a CONFIRMADA; si el plazo vence sin pago pasa a EXPIRADA y libera el horario.
-- Las reservas que ya existen siguen CONFIRMADAS: no se les pide pago retroactivamente.

ALTER TABLE reservas DROP CONSTRAINT ck_reservas_estado;
ALTER TABLE reservas ADD CONSTRAINT ck_reservas_estado
    CHECK (estado IN ('PENDIENTE', 'CONFIRMADA', 'CANCELADA', 'EXPIRADA'));

-- Solo se llena mientras la reserva está PENDIENTE.
ALTER TABLE reservas ADD COLUMN vence_en TIMESTAMP WITH TIME ZONE;

-- Una reserva pendiente también aparta el horario (si no, dos personas podrían "reservar"
-- la misma hora mientras una paga). Cancelada o expirada lo liberan sin borrarse.
DROP INDEX ux_reservas_turno_confirmado;
CREATE UNIQUE INDEX ux_reservas_turno_activo
    ON reservas (cancha_id, fecha, hora)
    WHERE estado IN ('PENDIENTE', 'CONFIRMADA');

-- Para que la tarea que libera horarios vencidos no recorra toda la tabla.
CREATE INDEX ix_reservas_vence ON reservas (vence_en) WHERE estado = 'PENDIENTE';
