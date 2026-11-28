-- Reservas SIMULADAS para ver el panel y la grilla con vida (demos, capturas, pruebas).
--
-- NO es una migración de Flyway a propósito: no vive en db/migration, así que nunca se corre
-- sola ni llega a producción sin que alguien lo decida. Se ejecuta a mano:
--
--   Local (Docker):  docker compose exec -T db psql -U cancha -d cancha < docs/datos-simulados.sql
--   Neon:            pegarlo en el SQL Editor de Neon (solo si quieres datos de mentira en producción;
--                    se verán como horas ocupadas en la web pública).
--
-- Reparte reservas al azar (clientes web, anotadas a mano, algunas canceladas y unos bloqueos)
-- en todas las canchas, entre `desde` y `hasta`. Cambia las dos fechas para otra semana.
-- Se puede correr varias veces: primero borra lo simulado anterior (solo lo marcado como
-- simulado: correos @simulado.cancha o notas que empiezan con "Simulado") y no toca reservas reales.

DO $$
DECLARE
  desde     date := DATE '2026-11-28';
  hasta     date := DATE '2026-12-05';
  nombres   text[] := ARRAY['Luis','María','Carlos','Ana','José','Lucía','Miguel','Rosa','Diego','Valeria',
                            'Jorge','Camila','Pedro','Fiorella','Andrés','Daniela','Raúl','Milagros','Renato','Sofía'];
  apellidos text[] := ARRAY['Quispe','Flores','Huamán','Rojas','Torres','Vargas','Mendoza','Castillo','Chávez','Ramos',
                            'Salazar','Paredes','Gutiérrez','Medina','Cruz','Ríos','Soto','Aguilar','Campos','Vega'];
  alfabeto  text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  c         record;
  d         date;
  h         int;
  dur       int;
  k         int;
  n         int := 0;
  v_tipo    text;
  v_estado  text;
  v_nombre  text;
  v_email   text;
  v_tel     text;
  v_notas   text;
  v_codigo  text;
  v_grupo   uuid;
  v_precio  numeric(8,2);
  prob      numeric;
BEGIN
  DELETE FROM reservas WHERE email_contacto LIKE '%@simulado.cancha' OR notas LIKE 'Simulado%';

  FOR c IN
    SELECT ca.id, ca.precio_dia, ca.precio_noche, s.hora_apertura, s.hora_cierre, s.hora_noche
      FROM canchas ca JOIN sedes s ON s.id = ca.sede_id
     WHERE ca.activa AND s.activa
  LOOP
    FOR d IN SELECT g::date FROM generate_series(desde, hasta, interval '1 day') AS g LOOP
      h := c.hora_apertura;
      WHILE h < c.hora_cierre LOOP
        -- Más movimiento de noche que de mañana, como en la realidad. La probabilidad va en una
        -- variable porque el THEN del CASE, dentro del IF, confunde al intérprete de plpgsql.
        prob := CASE WHEN h >= c.hora_noche THEN 0.55 WHEN h >= 15 THEN 0.30 ELSE 0.12 END;
        IF random() < prob THEN
          dur := 1 + floor(random() * 3)::int;
          IF h + dur > c.hora_cierre THEN dur := c.hora_cierre - h; END IF;

          IF NOT EXISTS (SELECT 1 FROM reservas r
                          WHERE r.cancha_id = c.id AND r.fecha = d AND r.estado = 'CONFIRMADA'
                            AND r.hora >= h AND r.hora < h + dur) THEN
            n := n + 1;
            v_tipo   := CASE WHEN random() < 0.82 THEN 'CLIENTE' ELSE 'MANUAL' END;
            v_estado := CASE WHEN random() < 0.08 THEN 'CANCELADA' ELSE 'CONFIRMADA' END;
            v_nombre := nombres[1 + floor(random() * array_length(nombres, 1))::int] || ' '
                   || apellidos[1 + floor(random() * array_length(apellidos, 1))::int];
            v_tel    := '9' || lpad(floor(random() * 100000000)::int::text, 8, '0');
            v_codigo := 'RES-' || (SELECT string_agg(substr(alfabeto, 1 + floor(random() * length(alfabeto))::int, 1), '')
                                   FROM generate_series(1, 8));
            v_grupo  := gen_random_uuid();
            IF v_tipo = 'CLIENTE' THEN
              v_email := lower(replace(translate(v_nombre, 'áéíóúñÁÉÍÓÚÑ', 'aeiounAEIOUN'), ' ', '.')) || n || '@simulado.cancha';
              v_notas := NULL;
            ELSE
              v_email := NULL;
              v_notas := 'Simulado: reserva por teléfono';
            END IF;

            FOR k IN 0 .. dur - 1 LOOP
              v_precio := CASE WHEN h + k >= c.hora_noche THEN c.precio_noche ELSE c.precio_dia END;
              INSERT INTO reservas (cancha_id, fecha, hora, precio, estado, created_at, grupo, codigo, tipo,
                                    nombre_contacto, email_contacto, telefono_contacto, notas)
              VALUES (c.id, d, h + k, v_precio, v_estado, now() - random() * interval '5 days', v_grupo, v_codigo, v_tipo,
                      v_nombre, v_email, v_tel, v_notas);
            END LOOP;
          END IF;
          h := h + dur;
        ELSE
          h := h + 1;
        END IF;
      END LOOP;
    END LOOP;
  END LOOP;

  -- Unos bloqueos de mantenimiento (dos horas a media mañana) en canchas al azar.
  FOR c IN
    SELECT ca.id, s.hora_apertura, s.hora_cierre
      FROM canchas ca JOIN sedes s ON s.id = ca.sede_id
     WHERE ca.activa AND s.activa ORDER BY random() LIMIT 4
  LOOP
    d := desde + floor(random() * (hasta - desde + 1))::int;
    h := GREATEST(c.hora_apertura, 9);
    IF h + 2 <= c.hora_cierre AND NOT EXISTS (SELECT 1 FROM reservas r
                                                WHERE r.cancha_id = c.id AND r.fecha = d AND r.estado = 'CONFIRMADA'
                                                  AND r.hora >= h AND r.hora < h + 2) THEN
      v_grupo  := gen_random_uuid();
      v_codigo := 'RES-' || (SELECT string_agg(substr(alfabeto, 1 + floor(random() * length(alfabeto))::int, 1), '')
                             FROM generate_series(1, 8));
      FOR k IN 0 .. 1 LOOP
        INSERT INTO reservas (cancha_id, fecha, hora, precio, estado, created_at, grupo, codigo, tipo,
                              nombre_contacto, email_contacto, telefono_contacto, notas)
        VALUES (c.id, d, h + k, 0, 'CONFIRMADA', now(), v_grupo, v_codigo, 'BLOQUEO', 'Bloqueo', NULL, NULL,
                'Simulado: mantenimiento del césped');
      END LOOP;
    END IF;
  END LOOP;

  RAISE NOTICE 'Reservas simuladas creadas: % (más bloqueos)', n;
END $$;
