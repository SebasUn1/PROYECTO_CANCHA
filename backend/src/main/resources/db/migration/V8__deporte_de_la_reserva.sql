-- La cancha se alquila para fútbol o para vóley. Las reservas que ya existen eran de fútbol.
-- Un bloqueo no es de ningún deporte: queda con el valor por defecto y la web no lo muestra.
ALTER TABLE reservas
    ADD COLUMN deporte VARCHAR(10) NOT NULL DEFAULT 'FUTBOL',
    ADD CONSTRAINT ck_reservas_deporte CHECK (deporte IN ('FUTBOL', 'VOLEY'));
