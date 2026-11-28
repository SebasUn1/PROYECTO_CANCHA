-- Reservar sin cuenta (invitado) y por varias horas seguidas.
--
-- Cada hora sigue siendo UNA fila: así el índice único parcial de V2
-- (ux_reservas_turno_confirmado) sigue evitando el doble agendamiento sin cambios.
-- Las filas de una misma reserva comparten `grupo`; el backend las junta al responder.

ALTER TABLE reservas ALTER COLUMN user_id DROP NOT NULL;

ALTER TABLE reservas
    ADD COLUMN grupo             UUID,
    ADD COLUMN nombre_contacto   VARCHAR(255),
    ADD COLUMN email_contacto    VARCHAR(255),
    ADD COLUMN telefono_contacto VARCHAR(20),
    ADD COLUMN notas             VARCHAR(300);

-- Las reservas que ya existen eran de 1 hora y de una persona con cuenta.
UPDATE reservas r
   SET grupo = gen_random_uuid(),
       nombre_contacto = u.name,
       email_contacto = u.email
  FROM users u
 WHERE u.id = r.user_id;

ALTER TABLE reservas
    ALTER COLUMN grupo SET NOT NULL,
    ALTER COLUMN nombre_contacto SET NOT NULL,
    ALTER COLUMN email_contacto SET NOT NULL;

CREATE INDEX ix_reservas_grupo ON reservas (grupo);
-- Para contar las reservas pendientes de un invitado (se le identifica por su correo).
CREATE INDEX ix_reservas_email ON reservas (email_contacto, fecha);
