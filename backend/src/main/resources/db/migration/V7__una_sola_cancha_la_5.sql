-- El negocio arranca con UNA sola cancha: "Campo Deportivo La 5" (Av. La Paz 526, San Miguel).
-- Las otras sedes y canchas de la demo (V3) no se borran: se desactivan con `activa = FALSE`.
-- Así no se pierde ninguna reserva ya hecha y, si el negocio crece, basta reactivarlas
-- (o agregar canchas nuevas con otra migración). La API solo muestra lo activo.
-- Se conserva el slug 'san-miguel' para no romper enlaces ni la foto public/sedes/san-miguel.jpg.

UPDATE canchas SET activa = FALSE
 WHERE sede_id IN (SELECT id FROM sedes WHERE slug <> 'san-miguel');
UPDATE sedes SET activa = FALSE WHERE slug <> 'san-miguel';

-- Dentro de San Miguel queda una sola cancha; la segunda de la demo se desactiva.
UPDATE canchas SET activa = FALSE
 WHERE nombre = 'Cancha 2' AND sede_id = (SELECT id FROM sedes WHERE slug = 'san-miguel');
UPDATE canchas SET nombre = 'Campo Deportivo La 5'
 WHERE nombre = 'Cancha 1' AND sede_id = (SELECT id FROM sedes WHERE slug = 'san-miguel');

-- Datos reales del local. Teléfono, precios, tipo de cancha y servicios siguen siendo
-- provisionales: se cambian con una migración nueva cuando el dueño los confirme.
UPDATE sedes
   SET nombre      = 'Campo Deportivo La 5',
       distrito    = 'San Miguel',
       direccion   = 'Av. La Paz 526',
       referencia  = NULL,
       telefono    = '+51 900 000 001',
       descripcion = 'Cancha de grass sintético en San Miguel. Reserva tu hora en línea y paga por Yape o transferencia.',
       servicios   = ''
 WHERE slug = 'san-miguel';
