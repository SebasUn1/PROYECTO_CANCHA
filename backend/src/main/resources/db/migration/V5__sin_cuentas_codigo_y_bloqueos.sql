-- Se quitan las cuentas de clientes: se reserva sin registrarse y cada reserva se
-- consulta y cancela con un código. Solo quedan administradores en `users`.
-- También entran las reservas manuales (por teléfono) y los bloqueos de horas, que son
-- filas de `reservas` de otro `tipo`: así el índice único de V2 impide que un bloqueo y
-- una reserva se pisen, igual que dos reservas.

ALTER TABLE reservas
    ADD COLUMN codigo VARCHAR(20),
    ADD COLUMN tipo   VARCHAR(10) NOT NULL DEFAULT 'CLIENTE',
    ADD CONSTRAINT ck_reservas_tipo CHECK (tipo IN ('CLIENTE', 'MANUAL', 'BLOQUEO'));

-- Las reservas que ya existen reciben un código derivado de su grupo (todas las horas
-- de una reserva comparten el mismo).
UPDATE reservas SET codigo = 'RES-' || upper(substr(md5(grupo::text), 1, 8));
ALTER TABLE reservas ALTER COLUMN codigo SET NOT NULL;
CREATE INDEX ix_reservas_codigo ON reservas (codigo);

-- Una reserva manual o un bloqueo pueden no tener correo.
ALTER TABLE reservas ALTER COLUMN email_contacto DROP NOT NULL;

-- Ya no se liga una reserva a una cuenta. DROP COLUMN se lleva su índice y su clave foránea.
ALTER TABLE reservas DROP COLUMN user_id;

-- Cuentas de clientes fuera. Los administradores se crean al arrancar desde las
-- variables ADMIN_EMAIL y ADMIN_PASSWORD, no desde la API.
DELETE FROM users WHERE role <> 'ADMIN';
