-- Los eventos (cumpleaños, torneos) se anotan a mano con un precio acordado: nuevo valor de deporte.
ALTER TABLE reservas DROP CONSTRAINT ck_reservas_deporte;
ALTER TABLE reservas
    ADD CONSTRAINT ck_reservas_deporte CHECK (deporte IN ('FUTBOL', 'VOLEY', 'EVENTO'));

-- Tarifas referenciales de Campo Deportivo La 5 (cancha de grass sintético en San Miguel):
-- S/ 80 la hora de día y S/ 130 la de noche (con luz). Para ubicarse: la Municipalidad de
-- San Miguel cobraba S/ 70 y S/ 120 por su césped artificial (2024); un local privado cobra
-- algo más. Son estimaciones: el dueño debe confirmarlas y, si difieren, se corrigen con otra migración.
UPDATE canchas
   SET precio_dia = 80.00, precio_noche = 130.00
 WHERE sede_id = (SELECT id FROM sedes WHERE slug = 'san-miguel') AND activa;
