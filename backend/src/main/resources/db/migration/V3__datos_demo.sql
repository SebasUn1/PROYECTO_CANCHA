-- Datos de DEMOSTRACIÓN: 4 sedes en 4 distritos de Lima. Direcciones y teléfonos son
-- de ejemplo; reemplázalos por los reales del negocio antes de publicar (con una
-- migración nueva, V4__..., porque ésta ya quedó aplicada). Está separada del esquema
-- (V2) para que un entorno sin datos de ejemplo pueda omitirla.

INSERT INTO sedes (slug, nombre, distrito, direccion, referencia, telefono, descripcion, servicios, hora_apertura, hora_cierre, hora_noche) VALUES
('los-olivos', 'Cancha Viva Los Olivos', 'Los Olivos',
 'Av. Carlos Izaguirre 1450', 'A dos cuadras del paradero principal', '+51 900 000 001',
 'La sede más grande del norte: tres canchas de grass sintético con luz de estadio y graderías para los hinchas.',
 'Vestuarios,Estacionamiento,Cafetería,Graderías,Wi-Fi', 8, 24, 18),
('san-miguel', 'Cancha Viva San Miguel', 'San Miguel',
 'Av. La Marina 2310', 'Frente al parque, al costado de la botica', '+51 900 000 002',
 'Dos canchas a minutos de la Costa Verde. Buena para jugar después del trabajo.',
 'Vestuarios,Estacionamiento,Bebidas', 9, 24, 18),
('surco', 'Cancha Viva Surco', 'Santiago de Surco',
 'Av. Primavera 1890', 'Por el centro comercial, ingreso por la calle lateral', '+51 900 000 003',
 'Tres canchas, una de ellas techada para jugar aunque llueva o caiga la garúa.',
 'Vestuarios,Duchas,Estacionamiento,Cafetería,Wi-Fi', 8, 23, 18),
('ate', 'Cancha Viva Ate', 'Ate',
 'Av. Nicolás Ayllón 3300', 'Cerca al óvalo, a una cuadra de la avenida', '+51 900 000 004',
 'Dos canchas amplias con estacionamiento propio. Se llena rápido los fines de semana.',
 'Vestuarios,Estacionamiento,Parrillas', 10, 24, 18);

INSERT INTO canchas (sede_id, nombre, tipo, techada, precio_dia, precio_noche)
SELECT s.id, c.nombre, c.tipo, c.techada, c.precio_dia, c.precio_noche
FROM (VALUES
    ('los-olivos', 'Cancha 1', 'F7', FALSE, 70.00, 110.00),
    ('los-olivos', 'Cancha 2', 'F7', FALSE, 70.00, 110.00),
    ('los-olivos', 'Cancha 3', 'F5', TRUE,  60.00,  90.00),
    ('san-miguel', 'Cancha 1', 'F7', FALSE, 80.00, 120.00),
    ('san-miguel', 'Cancha 2', 'F6', FALSE, 70.00, 100.00),
    ('surco',      'Cancha 1', 'F7', FALSE, 90.00, 140.00),
    ('surco',      'Cancha 2', 'F7', TRUE,  100.00, 150.00),
    ('surco',      'Cancha 3', 'F5', FALSE, 70.00, 110.00),
    ('ate',        'Cancha 1', 'F7', FALSE, 60.00,  95.00),
    ('ate',        'Cancha 2', 'F6', FALSE, 55.00,  85.00)
) AS c (slug, nombre, tipo, techada, precio_dia, precio_noche)
JOIN sedes s ON s.slug = c.slug;
