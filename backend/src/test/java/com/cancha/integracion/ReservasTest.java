package com.cancha.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/**
 * Sedes, horarios, reservas sin cuenta (con código) y el panel del administrador. Cada test
 * crea su propia sede con SQL en vez de usar los datos de demostración (V3), así que siguen
 * pasando si esos datos cambian. Las fechas son "mañana" en Lima, la zona del negocio, para
 * no depender de la hora a la que corre el test.
 */
class ReservasTest extends IntegracionTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final LocalDate MANANA = LocalDate.now(LIMA).plusDays(1);
    private static final AtomicInteger IPS = new AtomicInteger();

    private record Local(String slug, Long canchaId) {
    }

    /** Una sede con una cancha F7 (S/ 70 de día, S/ 110 desde las 18:00). */
    private Local local(int apertura, int cierre) {
        String slug = "test-" + UUID.randomUUID().toString().substring(0, 8);
        Long sedeId = jdbc.queryForObject("""
            insert into sedes (slug, nombre, distrito, direccion, telefono, hora_apertura, hora_cierre, hora_noche)
            values (?, ?, 'Distrito de prueba', 'Av. Prueba 1', '999111222', ?, ?, 18) returning id
            """, Long.class, slug, "Sede " + slug, apertura, cierre);
        Long canchaId = jdbc.queryForObject("""
            insert into canchas (sede_id, nombre, tipo, techada, precio_dia, precio_noche)
            values (?, 'Cancha de prueba', 'F7', false, 70, 110) returning id
            """, Long.class, sedeId);
        return new Local(slug, canchaId);
    }

    /** Una IP distinta por llamada: el límite por IP de los clientes no debe cruzar tests. */
    private static String ipNueva() {
        return "10.9." + (IPS.incrementAndGet() / 250) + "." + (IPS.get() % 250 + 1);
    }

    private static String pedido(Long canchaId, LocalDate fecha, int hora, int duracion, String correo) {
        return """
            {"canchaId": %d, "fecha": "%s", "hora": %d, "duracion": %d, "nombre": "Gabi Cliente",
             "email": "%s", "telefono": "987654321", "notas": "Llevamos pelota"}
            """.formatted(canchaId, fecha, hora, duracion, correo);
    }

    /** Reserva como un cliente cualquiera (sin sesión, desde una IP propia). */
    private Respuesta reservar(Local l, LocalDate fecha, int hora, int duracion) {
        return postDesde(ipNueva(), "/api/reservas", pedido(l.canchaId(), fecha, hora, duracion, correoUnico("gabi")));
    }

    private JsonNode horas(Local l, LocalDate fecha) {
        return get("/api/sedes/" + l.slug() + "/disponibilidad?fecha=" + fecha, null).get("canchas").get(0).get("horas");
    }

    private static String manual(Long canchaId, LocalDate fecha, int hora, int duracion) {
        return """
            {"canchaId": %d, "fecha": "%s", "hora": %d, "duracion": %d, "nombre": "Pedro Telefono",
             "telefono": "912345678", "notas": "Llamó para reservar"}
            """.formatted(canchaId, fecha, hora, duracion);
    }

    // ---------------------------------------------------------------- público

    @Test
    void lasSedesYSusHorariosSonPublicos() {
        Local l = local(8, 24);

        Respuesta lista = get("/api/sedes", null);
        assertThat(lista.status()).isEqualTo(200);
        boolean estaLaSede = false;
        for (JsonNode sede : lista.cuerpo()) {
            estaLaSede |= sede.get("slug").asString().equals(l.slug());
        }
        assertThat(estaLaSede).isTrue();

        Respuesta detalle = get("/api/sedes/" + l.slug(), null);
        assertThat(detalle.get("canchas").size()).isEqualTo(1);
        assertThat(detalle.get("canchas").get(0).get("tipoEtiqueta").asString()).isEqualTo("Fútbol 7");
        assertThat(get("/api/sedes/no-existe", null).status()).isEqualTo(404);
    }

    @Test
    void laGrillaMarcaLoOcupadoYAplicaElPrecioDeNoche() {
        Local l = local(8, 24);
        assertThat(reservar(l, MANANA, 20, 1).status()).isEqualTo(201);

        JsonNode horas = horas(l, MANANA);
        // La primera hora de la lista es la de apertura (8:00).
        assertThat(horas.size()).isEqualTo(16);
        assertThat(horas.get(12).get("hora").asInt()).isEqualTo(20);
        assertThat(horas.get(12).get("estado").asString()).isEqualTo("OCUPADA");
        assertThat(horas.get(11).get("estado").asString()).isEqualTo("LIBRE");
        assertThat(horas.get(11).get("precio").asDouble()).isEqualTo(110.0);
        assertThat(horas.get(2).get("precio").asDouble()).isEqualTo(70.0);
        // Nunca se muestra quién reservó.
        assertThat(horas.get(12).has("cliente")).isFalse();
    }

    @Test
    void unaFechaConFormatoInvalidoDa400() {
        Local l = local(8, 24);
        assertThat(get("/api/sedes/" + l.slug() + "/disponibilidad?fecha=mañana", null).status()).isEqualTo(400);
    }

    @Test
    void sePuedeReservarSinCuentaYSeRecibeUnCodigo() {
        Local l = local(8, 24);
        Respuesta r = reservar(l, MANANA, 21, 1);
        assertThat(r.status()).isEqualTo(201);
        // Nace por pagar: el cliente tiene un plazo para mandar su comprobante.
        assertThat(r.get("estado").asString()).isEqualTo("PENDIENTE");
        assertThat(r.get("venceEn").isNull()).isFalse();
        assertThat(r.get("precio").asDouble()).isEqualTo(110.0);
        assertThat(r.get("codigo").asString()).matches("RES-[A-HJKMNP-Z2-9]{8}");
        assertThat(r.get("sedeTelefono").asString()).isEqualTo("999111222");
        // Los datos de contacto no vuelven en la respuesta pública.
        assertThat(r.get("cliente").isNull()).isTrue();
        assertThat(r.get("clienteTelefono").isNull()).isTrue();
    }

    @Test
    void laCanchaSeReservaParaFutbolOVoleyYSinDecirNadaEsFutbol() {
        Local l = local(8, 24);
        assertThat(reservar(l, MANANA, 10, 1).get("deporte").asString()).isEqualTo("FUTBOL");

        Respuesta voley = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 12, "nombre": "Gabi", "email": "%s",
             "telefono": "987654321", "deporte": "VOLEY"}
            """.formatted(l.canchaId(), MANANA, correoUnico("voley")));
        assertThat(voley.status()).isEqualTo(201);
        assertThat(voley.get("deporte").asString()).isEqualTo("VOLEY");
        // Con su código se ve el mismo deporte.
        String codigo = voley.get("codigo").asString();
        assertThat(get("/api/reservas/" + codigo, null).get("deporte").asString()).isEqualTo("VOLEY");

        Respuesta raro = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 14, "nombre": "Gabi", "email": "%s",
             "telefono": "987654321", "deporte": "TENIS"}
            """.formatted(l.canchaId(), MANANA, correoUnico("tenis")));
        assertThat(raro.status()).isEqualTo(400);
    }

    private static String manualCon(Long canchaId, LocalDate fecha, int hora, int duracion, String deporte, String precio) {
        return """
            {"canchaId": %d, "fecha": "%s", "hora": %d, "duracion": %d, "nombre": "Evento Prueba",
             "deporte": "%s"%s}
            """.formatted(canchaId, fecha, hora, duracion, deporte, precio == null ? "" : ", \"precio\": " + precio);
    }

    @Test
    void elAdministradorAnotaEventosConPrecioYPuedeAjustarElPrecioDeUnPartido() {
        Local l = local(8, 24);
        // Un evento exige precio: la tarifa de la cancha no dice cuánto vale.
        assertThat(post("/api/admin/reservas", admin(), manualCon(l.canchaId(), MANANA, 10, 3, "EVENTO", null)).status())
            .isEqualTo(400);
        Respuesta evento = post("/api/admin/reservas", admin(), manualCon(l.canchaId(), MANANA, 10, 3, "EVENTO", "500.50"));
        assertThat(evento.status()).isEqualTo(201);
        assertThat(evento.get("deporte").asString()).isEqualTo("EVENTO");
        assertThat(evento.get("estado").asString()).isEqualTo("CONFIRMADA");
        assertThat(evento.get("precio").asDouble()).isEqualTo(500.5);
        assertThat(evento.get("duracion").asInt()).isEqualTo(3);

        // Sin precio rige la tarifa (dos horas de noche a 110); con precio, el acordado (un descuento).
        assertThat(post("/api/admin/reservas", admin(), manualCon(l.canchaId(), MANANA, 20, 2, "FUTBOL", null))
            .get("precio").asDouble()).isEqualTo(220.0);
        Respuesta conDescuento = post("/api/admin/reservas", admin(), manualCon(l.canchaId(), MANANA, 14, 1, "VOLEY", "50"));
        assertThat(conDescuento.get("precio").asDouble()).isEqualTo(50.0);
        assertThat(conDescuento.get("deporte").asString()).isEqualTo("VOLEY");

        // Un cliente de la web no puede pedir un evento ni fijar el precio.
        Respuesta cliente = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 16, "nombre": "Gabi", "email": "%s",
             "telefono": "987654321", "deporte": "EVENTO"}
            """.formatted(l.canchaId(), MANANA, correoUnico("evento")));
        assertThat(cliente.status()).isEqualTo(400);
    }

    @Test
    void elAdministradorEditaLaDuracionYElPrecioDeUnaReservaConfirmada() {
        Local l = local(8, 24);
        Respuesta nueva = reservar(l, MANANA, 10, 1);
        Long id = nueva.get("id").asLong();
        // Aún por pagar: primero se confirma.
        assertThat(patch("/api/admin/reservas/" + id, admin(), "{\"duracion\": 2}").status()).isEqualTo(400);
        post("/api/admin/reservas/" + id + "/confirmar", admin(), "");

        assertThat(patch("/api/admin/reservas/" + id, null, "{\"duracion\": 2}").status()).isEqualTo(401);
        assertThat(patch("/api/admin/reservas/" + id, admin(), "{}").status()).isEqualTo(400);
        assertThat(patch("/api/admin/reservas/" + id, admin(), "{\"duracion\": 0}").status()).isEqualTo(400);

        // Alargar a 3 horas: se suman las horas libres a la tarifa del día (3 x 70).
        Respuesta larga = patch("/api/admin/reservas/" + id, admin(), "{\"duracion\": 3}");
        assertThat(larga.status()).isEqualTo(200);
        assertThat(larga.get("duracion").asInt()).isEqualTo(3);
        assertThat(larga.get("precio").asDouble()).isEqualTo(210.0);
        assertThat(horas(l, MANANA).get(4).get("estado").asString()).isEqualTo("OCUPADA");

        // Un descuento: el total queda en lo acordado, repartido entre las horas sin perder centavos.
        Respuesta descuento = patch("/api/admin/reservas/" + id, admin(), "{\"precio\": 100}");
        assertThat(descuento.get("precio").asDouble()).isEqualTo(100.0);

        // Acortar libera las últimas horas.
        Respuesta corta = patch("/api/admin/reservas/" + id, admin(), "{\"duracion\": 1, \"precio\": 60}");
        assertThat(corta.get("duracion").asInt()).isEqualTo(1);
        assertThat(corta.get("precio").asDouble()).isEqualTo(60.0);
        assertThat(horas(l, MANANA).get(3).get("estado").asString()).isEqualTo("LIBRE");

        // No se alarga sobre una hora ocupada por otra reserva.
        post("/api/admin/reservas", admin(), manual(l.canchaId(), MANANA, 11, 1));
        assertThat(patch("/api/admin/reservas/" + id, admin(), "{\"duracion\": 2}").status()).isEqualTo(400);
        assertThat(patch("/api/admin/reservas/999999", admin(), "{\"duracion\": 2}").status()).isEqualTo(404);
    }

    @Test
    void laContabilidadSumaLoConfirmadoPorDeporteYAparteLoPorCobrar() {
        Local l = local(8, 24);
        String mes = MANANA.toString().substring(0, 7);
        assertThat(get("/api/admin/contabilidad?mes=" + mes, null).status()).isEqualTo(401);
        assertThat(get("/api/admin/contabilidad?mes=2026-13", admin()).status()).isEqualTo(400);

        Respuesta antes = get("/api/admin/contabilidad?mes=" + mes, admin());
        assertThat(antes.status()).isEqualTo(200);
        assertThat(antes.get("lineas").size()).isEqualTo(3);
        double eventosAntes = antes.get("lineas").get(2).get("total").asDouble();
        double totalAntes = antes.get("total").asDouble();
        double porCobrarAntes = antes.get("porCobrar").asDouble();

        post("/api/admin/reservas", admin(), manualCon(l.canchaId(), MANANA, 10, 2, "EVENTO", "300"));
        reservar(l, MANANA, 14, 1); // por pagar: no suma al total, sí a lo por cobrar

        Respuesta despues = get("/api/admin/contabilidad?mes=" + mes, admin());
        assertThat(despues.get("lineas").get(0).get("deporte").asString()).isEqualTo("FUTBOL");
        assertThat(despues.get("lineas").get(2).get("total").asDouble()).isEqualTo(eventosAntes + 300.0);
        assertThat(despues.get("total").asDouble()).isEqualTo(totalAntes + 300.0);
        assertThat(despues.get("porCobrar").asDouble()).isEqualTo(porCobrarAntes + 70.0);
    }

    @Test
    void losErroresDeValidacionVanEnEspanolYElCorreoPideUnDominio() {
        Local l = local(8, 24);
        // Sin nombre: el mensaje es en español y el campo se nombra como lo ve la persona.
        Respuesta sinNombre = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 10, "nombre": "  ", "email": "g@test.cancha", "telefono": "987654321"}
            """.formatted(l.canchaId(), MANANA));
        assertThat(sinNombre.status()).isEqualTo(400);
        assertThat(sinNombre.get("error").asString()).startsWith("Nombre: ").doesNotContain("must");

        // "ana@test" pasa el validador estándar pero no sirve para mandar un correo.
        Respuesta sinDominio = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 10, "nombre": "Ana", "email": "ana@test", "telefono": "987654321"}
            """.formatted(l.canchaId(), MANANA));
        assertThat(sinDominio.status()).isEqualTo(400);
        assertThat(sinDominio.get("error").asString()).startsWith("Correo: ");
    }

    @Test
    void elHistorialBuscaSinImportarTildesNiMayusculas() {
        Local l = local(8, 24);
        post("/api/admin/reservas", admin(), """
            {"canchaId": %d, "fecha": "%s", "hora": 10, "nombre": "Ñandú Pérez", "telefono": "912345678"}
            """.formatted(l.canchaId(), MANANA));
        for (String q : new String[] {"perez", "PÉREZ", "nandu", "ñandú"}) {
            Respuesta r = get("/api/admin/historial?desde=" + MANANA + "&hasta=" + MANANA + "&q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8), admin());
            assertThat(r.status()).isEqualTo(200);
            boolean esta = false;
            for (JsonNode f : r.cuerpo()) {
                esta |= f.get("canchaId").asLong() == l.canchaId();
            }
            assertThat(esta).as("buscar «%s»", q).isTrue();
        }
    }

    @Test
    void sinNombreCorreoYTelefonoNoSeReserva() {
        Local l = local(8, 24);
        Respuesta sinNada = postDesde(ipNueva(), "/api/reservas",
            "{\"canchaId\": %d, \"fecha\": \"%s\", \"hora\": 10}".formatted(l.canchaId(), MANANA));
        assertThat(sinNada.status()).isEqualTo(400);

        Respuesta malTel = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 10, "nombre": "Gabi", "email": "g@test.cancha",
             "telefono": "12345"}
            """.formatted(l.canchaId(), MANANA));
        assertThat(malTel.status()).isEqualTo(400);

        Respuesta malCorreo = postDesde(ipNueva(), "/api/reservas", """
            {"canchaId": %d, "fecha": "%s", "hora": 10, "nombre": "Gabi", "email": "no-es-correo",
             "telefono": "987654321"}
            """.formatted(l.canchaId(), MANANA));
        assertThat(malCorreo.status()).isEqualTo(400);
    }

    @Test
    void dosPersonasNoPuedenTenerElMismoTurno() {
        Local l = local(8, 24);
        assertThat(reservar(l, MANANA, 21, 1).status()).isEqualTo(201);
        Respuesta segunda = reservar(l, MANANA, 21, 1);
        assertThat(segunda.status()).isEqualTo(400);
        assertThat(segunda.get("error").asString()).contains("ya fue reservado");
    }

    @Test
    void noSeReservaFueraDeHorarioNiEnElPasadoNiMuyLejos() {
        Local l = local(8, 23);

        Respuesta temprano = reservar(l, MANANA, 7, 1);
        assertThat(temprano.status()).isEqualTo(400);
        assertThat(temprano.get("error").asString()).contains("horario de atención");
        // Cierra a las 23:00: el último turno empieza a las 22:00.
        assertThat(reservar(l, MANANA, 23, 1).status()).isEqualTo(400);

        assertThat(reservar(l, MANANA.minusDays(2), 20, 1).get("error").asString()).contains("ya pasó");
        assertThat(reservar(l, MANANA.plusDays(40), 20, 1).get("error").asString()).contains("30 días");
        assertThat(postDesde(ipNueva(), "/api/reservas", pedido(999999L, MANANA, 20, 1, "a@test.cancha")).status())
            .isEqualTo(404);
    }

    @Test
    void unaHoraQueYaEmpezoHoyNoSeReserva() {
        // Sede abierta las 24 horas: la hora 0 de hoy ya empezó a cualquier hora del día.
        Local l = local(0, 24);
        Respuesta r = reservar(l, LocalDate.now(LIMA), 0, 1);
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.get("error").asString()).contains("ya empezó");
    }

    @Test
    void unCorreoTieneUnTopeDeReservasPendientes() {
        Local l = local(0, 24);
        String correo = correoUnico("gabi");
        for (int hora = 10; hora < 15; hora++) {
            assertThat(postDesde(ipNueva(), "/api/reservas", pedido(l.canchaId(), MANANA, hora, 1, correo)).status())
                .isEqualTo(201);
        }
        Respuesta sexta = postDesde(ipNueva(), "/api/reservas", pedido(l.canchaId(), MANANA, 15, 1, correo));
        assertThat(sexta.status()).isEqualTo(400);
        assertThat(sexta.get("error").asString()).contains("reservas por jugar");
    }

    @Test
    void sinCuentaHayUnLimiteDeReservasPorIp() {
        Local l = local(0, 24);
        String ip = ipNueva();
        int creadas = 0;
        Respuesta ultima = null;
        // Cada pedido es de un correo distinto (no choca con el tope por correo) pero de la misma IP.
        for (int i = 0; i < 12; i++) {
            ultima = postDesde(ip, "/api/reservas", pedido(l.canchaId(), MANANA, i, 1, correoUnico("gabi")));
            if (ultima.status() == 201) {
                creadas++;
            }
        }
        assertThat(creadas).isEqualTo(10);
        assertThat(ultima.status()).isEqualTo(429);
    }

    @Test
    void unaReservaDeVariasHorasApartaTodasYSumaElPrecio() {
        Local l = local(8, 24);
        // 17:00 (día, S/ 70) + 18:00 y 19:00 (noche, S/ 110 cada una).
        Respuesta r = reservar(l, MANANA, 17, 3);
        assertThat(r.status()).isEqualTo(201);
        assertThat(r.get("hora").asInt()).isEqualTo(17);
        assertThat(r.get("duracion").asInt()).isEqualTo(3);
        assertThat(r.get("precio").asDouble()).isEqualTo(290.0);

        JsonNode horas = horas(l, MANANA);
        // La grilla empieza a las 8:00: 17, 18 y 19 son los índices 9, 10 y 11.
        for (int i = 9; i <= 11; i++) {
            assertThat(horas.get(i).get("estado").asString()).isEqualTo("OCUPADA");
        }
        assertThat(horas.get(8).get("estado").asString()).isEqualTo("LIBRE");
        assertThat(horas.get(12).get("estado").asString()).isEqualTo("LIBRE");
    }

    @Test
    void siUnaHoraDeLaReservaYaEstaTomadaNoSeApartaNinguna() {
        Local l = local(8, 24);
        assertThat(reservar(l, MANANA, 19, 1).status()).isEqualTo(201);

        Respuesta r = reservar(l, MANANA, 18, 2);
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.get("error").asString()).contains("ya fue reservado");
        // La hora 18, que sí estaba libre, no quedó apartada a medias.
        assertThat(horas(l, MANANA).get(10).get("estado").asString()).isEqualTo("LIBRE");
    }

    @Test
    void laDuracionTieneTopeYNoPuedePasarElCierre() {
        Local l = local(8, 23);
        assertThat(reservar(l, MANANA, 10, 4).status()).isEqualTo(400);

        // Cierra a las 23:00: 21:00 + 3 horas terminaría a medianoche.
        Respuesta pasaCierre = reservar(l, MANANA, 21, 3);
        assertThat(pasaCierre.status()).isEqualTo(400);
        assertThat(pasaCierre.get("error").asString()).contains("después del cierre");
    }

    // ------------------------------------------------------- ver y cancelar con código

    @Test
    void conElCodigoSeVeLaReservaSinDatosPersonales() {
        Local l = local(8, 24);
        String codigo = reservar(l, MANANA, 10, 2).get("codigo").asString();

        // El código no distingue mayúsculas ni espacios: se dicta por teléfono.
        Respuesta r = get("/api/reservas/" + codigo.toLowerCase(), null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.get("codigo").asString()).isEqualTo(codigo);
        assertThat(r.get("duracion").asInt()).isEqualTo(2);
        assertThat(r.get("cancelable").asBoolean()).isTrue();
        assertThat(r.get("cliente").isNull()).isTrue();
        assertThat(r.get("clienteEmail").isNull()).isTrue();
        assertThat(get("/api/reservas/RES-NOEXISTE", null).status()).isEqualTo(404);
    }

    @Test
    void cancelarConElCodigoLiberaTodasLasHoras() {
        Local l = local(8, 24);
        String codigo = reservar(l, MANANA, 10, 2).get("codigo").asString();

        Respuesta cancelada = delete("/api/reservas/" + codigo, null);
        assertThat(cancelada.status()).isEqualTo(200);
        assertThat(cancelada.get("estado").asString()).isEqualTo("CANCELADA");
        assertThat(delete("/api/reservas/" + codigo, null).status()).isEqualTo(400);

        JsonNode horas = horas(l, MANANA);
        assertThat(horas.get(2).get("estado").asString()).isEqualTo("LIBRE");
        assertThat(horas.get(3).get("estado").asString()).isEqualTo("LIBRE");
        // Y otra persona ya puede tomar ese horario.
        assertThat(reservar(l, MANANA, 10, 2).status()).isEqualTo(201);
        assertThat(delete("/api/reservas/RES-NOEXISTE", null).status()).isEqualTo(404);
    }

    @Test
    void conMenosDeDosHorasYaNoSeCancelaEnLaWebYSeDiceAQuienLlamar() {
        int proxima = LocalTime.now(LIMA).getHour() + 1;
        assumeTrue(proxima <= 23, "a las 23:xx no queda una hora de hoy dentro de las próximas 2 horas");
        Local l = local(0, 24);
        // El administrador anota una reserva que empieza dentro de menos de 2 horas.
        Respuesta manual = post("/api/admin/reservas", admin(), manual(l.canchaId(), LocalDate.now(LIMA), proxima, 1));
        assertThat(manual.status()).isEqualTo(201);

        Respuesta r = delete("/api/reservas/" + manual.get("codigo").asString(), null);
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.get("error").asString()).contains("Llama al administrador").contains("999111222");
    }

    // ------------------------------------------------------------------- pago

    @Test
    void unaReservaPorPagarSePuedeCancelarAunqueFaltePoco() {
        int proxima = LocalTime.now(LIMA).getHour() + 1;
        assumeTrue(proxima <= 23, "a las 23:xx no queda una hora de hoy dentro de las próximas 2 horas");
        Local l = local(0, 24);
        Respuesta r = reservar(l, LocalDate.now(LIMA), proxima, 1);
        assertThat(r.status()).isEqualTo(201);
        // Sin pago hecho no hay nada que devolver: la regla de las 2 horas es solo para lo pagado.
        assertThat(r.get("cancelable").asBoolean()).isTrue();
        assertThat(delete("/api/reservas/" + r.get("codigo").asString(), null).status()).isEqualTo(200);
    }

    @Test
    void elAdministradorConfirmaElPagoYDesdeAhoraRigeLaRegla() {
        Local l = local(8, 24);
        Respuesta nueva = reservar(l, MANANA, 10, 2);
        Long id = nueva.get("id").asLong();
        String codigo = nueva.get("codigo").asString();

        assertThat(post("/api/admin/reservas/" + id + "/confirmar", null, "").status()).isEqualTo(401);
        Respuesta confirmada = post("/api/admin/reservas/" + id + "/confirmar", admin(), "");
        assertThat(confirmada.status()).isEqualTo(200);
        assertThat(confirmada.get("estado").asString()).isEqualTo("CONFIRMADA");
        assertThat(confirmada.get("venceEn").isNull()).isTrue();

        // El cliente lo ve confirmado, y las dos horas siguen ocupadas.
        assertThat(get("/api/reservas/" + codigo, null).get("estado").asString()).isEqualTo("CONFIRMADA");
        assertThat(horas(l, MANANA).get(2).get("estado").asString()).isEqualTo("OCUPADA");
        assertThat(horas(l, MANANA).get(3).get("estado").asString()).isEqualTo("OCUPADA");

        assertThat(post("/api/admin/reservas/" + id + "/confirmar", admin(), "").status()).isEqualTo(400);
        assertThat(post("/api/admin/reservas/999999/confirmar", admin(), "").status()).isEqualTo(404);
    }

    @Test
    void unaReservaCanceladaNoSePuedeConfirmar() {
        Local l = local(8, 24);
        Respuesta nueva = reservar(l, MANANA, 10, 1);
        delete("/api/reservas/" + nueva.get("codigo").asString(), null);
        Respuesta r = post("/api/admin/reservas/" + nueva.get("id").asLong() + "/confirmar", admin(), "");
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.get("error").asString()).contains("cancelada");
    }

    @Test
    void siVenceElPlazoElHorarioQuedaLibreYLaReservaEsExpirada() {
        Local l = local(8, 24);
        Respuesta vieja = reservar(l, MANANA, 10, 2);
        String codigo = vieja.get("codigo").asString();
        // Se simula que pasaron los 120 minutos sin pago (la tarea o la próxima reserva la expiran).
        jdbc.update("update reservas set vence_en = now() - interval '1 minute' where codigo = ?", codigo);

        // La grilla ya muestra el horario libre, aunque la tarea no haya corrido.
        assertThat(horas(l, MANANA).get(2).get("estado").asString()).isEqualTo("LIBRE");
        assertThat(horas(l, MANANA).get(3).get("estado").asString()).isEqualTo("LIBRE");

        Respuesta consulta = get("/api/reservas/" + codigo, null);
        assertThat(consulta.get("estado").asString()).isEqualTo("EXPIRADA");
        assertThat(consulta.get("cancelable").asBoolean()).isFalse();
        Respuesta cancelar = delete("/api/reservas/" + codigo, null);
        assertThat(cancelar.status()).isEqualTo(400);
        assertThat(cancelar.get("error").asString()).contains("venció");

        // Ya no está en la agenda, pero el historial la guarda como expirada.
        for (JsonNode f : get("/api/admin/agenda?fecha=" + MANANA, admin()).cuerpo()) {
            assertThat(f.get("codigo").asString()).isNotEqualTo(codigo);
        }
        String rango = "desde=" + MANANA + "&hasta=" + MANANA + "&sede=" + l.slug();
        assertThat(get("/api/admin/historial?" + rango + "&estado=EXPIRADA", admin()).cuerpo().size()).isEqualTo(1);

        // Otra persona toma ese horario sin esperar a nadie.
        assertThat(reservar(l, MANANA, 10, 2).status()).isEqualTo(201);
        // Y ya no se puede confirmar la vieja: el horario tiene nueva dueña.
        Respuesta tarde = post("/api/admin/reservas/" + vieja.get("id").asLong() + "/confirmar", admin(), "");
        assertThat(tarde.status()).isEqualTo(400);
        assertThat(tarde.get("error").asString()).contains("otra persona");
    }

    @Test
    void unComprobanteTardioSeConfirmaSiElHorarioSigueLibre() {
        Local l = local(8, 24);
        Respuesta vieja = reservar(l, MANANA, 14, 1);
        jdbc.update("update reservas set vence_en = now() - interval '1 minute' where codigo = ?",
            vieja.get("codigo").asString());

        Respuesta r = post("/api/admin/reservas/" + vieja.get("id").asLong() + "/confirmar", admin(), "");
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.get("estado").asString()).isEqualTo("CONFIRMADA");
        assertThat(horas(l, MANANA).get(6).get("estado").asString()).isEqualTo("OCUPADA");
    }

    // ------------------------------------------------------------ administrador

    @Test
    void elPanelSoloEsParaElAdministrador() {
        assertThat(get("/api/admin/agenda", null).status()).isEqualTo(401);
        assertThat(get("/api/admin/historial?desde=" + MANANA + "&hasta=" + MANANA, null).status()).isEqualTo(401);
        assertThat(post("/api/admin/reservas", null, "{}").status()).isEqualTo(401);
        assertThat(post("/api/admin/bloqueos", null, "{}").status()).isEqualTo(401);
        assertThat(delete("/api/admin/reservas/1", null).status()).isEqualTo(401);
        assertThat(post("/api/admin/reservas/1/confirmar", null, "").status()).isEqualTo(401);
    }

    @Test
    void laAgendaMuestraAlClienteConSuTelefonoYCodigo() {
        Local l = local(8, 24);
        String codigo = reservar(l, MANANA, 14, 2).get("codigo").asString();

        Respuesta r = get("/api/admin/agenda?fecha=" + MANANA, admin());
        assertThat(r.status()).isEqualTo(200);
        JsonNode suya = null;
        for (JsonNode reserva : r.cuerpo()) {
            if (reserva.get("sedeSlug").asString().equals(l.slug())) {
                suya = reserva;
            }
        }
        assertThat(suya).isNotNull();
        assertThat(suya.get("codigo").asString()).isEqualTo(codigo);
        assertThat(suya.get("tipo").asString()).isEqualTo("CLIENTE");
        assertThat(suya.get("cliente").asString()).isEqualTo("Gabi Cliente");
        assertThat(suya.get("clienteTelefono").asString()).isEqualTo("987654321");
        assertThat(suya.get("duracion").asInt()).isEqualTo(2);
        assertThat(suya.get("notas").asString()).isEqualTo("Llevamos pelota");
    }

    @Test
    void elAdministradorAnotaUnaReservaManualSinCorreo() {
        Local l = local(8, 24);
        Respuesta r = post("/api/admin/reservas", admin(), manual(l.canchaId(), MANANA, 16, 2));
        assertThat(r.status()).isEqualTo(201);
        assertThat(r.get("tipo").asString()).isEqualTo("MANUAL");
        assertThat(r.get("cliente").asString()).isEqualTo("Pedro Telefono");
        assertThat(r.get("clienteEmail").isNull()).isTrue();
        // 16:00 y 17:00 son tarifa de día (la noche empieza a las 18:00).
        assertThat(r.get("precio").asDouble()).isEqualTo(70.0 + 70.0);

        // Ocupa el horario como cualquier reserva.
        assertThat(horas(l, MANANA).get(8).get("estado").asString()).isEqualTo("OCUPADA");
        assertThat(reservar(l, MANANA, 17, 1).status()).isEqualTo(400);
        // Y se puede consultar con su código, para el cliente que llamó.
        assertThat(get("/api/reservas/" + r.get("codigo").asString(), null).status()).isEqualTo(200);
        // Ni para el pasado ni sobre algo ya ocupado.
        assertThat(post("/api/admin/reservas", admin(), manual(l.canchaId(), MANANA.minusDays(2), 16, 1)).status())
            .isEqualTo(400);
        assertThat(post("/api/admin/reservas", admin(), manual(l.canchaId(), MANANA, 17, 1)).status()).isEqualTo(400);
    }

    @Test
    void unBloqueoImpideReservarYNoSeVeConElCodigo() {
        Local l = local(8, 24);
        Respuesta b = post("/api/admin/bloqueos", admin(), """
            {"canchaId": %d, "fecha": "%s", "hora": 9, "duracion": 4, "motivo": "Mantenimiento del césped"}
            """.formatted(l.canchaId(), MANANA));
        assertThat(b.status()).isEqualTo(201);
        assertThat(b.get("tipo").asString()).isEqualTo("BLOQUEO");
        assertThat(b.get("precio").asDouble()).isEqualTo(0.0);
        assertThat(b.get("notas").asString()).isEqualTo("Mantenimiento del césped");

        JsonNode horas = horas(l, MANANA);
        for (int i = 1; i <= 4; i++) {
            assertThat(horas.get(i).get("estado").asString()).isEqualTo("OCUPADA");
        }
        assertThat(reservar(l, MANANA, 10, 1).status()).isEqualTo(400);
        // Un bloqueo es interno: por código no existe.
        assertThat(get("/api/reservas/" + b.get("codigo").asString(), null).status()).isEqualTo(404);
        assertThat(delete("/api/reservas/" + b.get("codigo").asString(), null).status()).isEqualTo(404);
        // No se puede bloquear encima de una reserva que ya existe.
        assertThat(reservar(l, MANANA, 20, 1).status()).isEqualTo(201);
        Respuesta encima = post("/api/admin/bloqueos", admin(), """
            {"canchaId": %d, "fecha": "%s", "hora": 19, "duracion": 3, "motivo": "Torneo"}
            """.formatted(l.canchaId(), MANANA));
        assertThat(encima.status()).isEqualTo(400);
        assertThat(encima.get("error").asString()).contains("Cancélalo primero");
    }

    @Test
    void elAdministradorCancelaUnaReservaYQuitaUnBloqueo() {
        Local l = local(8, 24);
        Long reserva = reservar(l, MANANA, 10, 2).get("id").asLong();
        Long bloqueo = post("/api/admin/bloqueos", admin(), """
            {"canchaId": %d, "fecha": "%s", "hora": 15, "duracion": 2, "motivo": "Torneo"}
            """.formatted(l.canchaId(), MANANA)).get("id").asLong();

        Respuesta cancelada = delete("/api/admin/reservas/" + reserva, admin());
        assertThat(cancelada.status()).isEqualTo(200);
        assertThat(cancelada.get("estado").asString()).isEqualTo("CANCELADA");
        assertThat(delete("/api/admin/reservas/" + reserva, admin()).status()).isEqualTo(400);
        assertThat(delete("/api/admin/reservas/" + bloqueo, admin()).status()).isEqualTo(200);
        assertThat(delete("/api/admin/reservas/999999", admin()).status()).isEqualTo(404);

        JsonNode horas = horas(l, MANANA);
        assertThat(horas.get(2).get("estado").asString()).isEqualTo("LIBRE");
        assertThat(horas.get(3).get("estado").asString()).isEqualTo("LIBRE");
        assertThat(horas.get(7).get("estado").asString()).isEqualTo("LIBRE");
        // La agenda del día ya no las lista; el historial sí, canceladas.
        for (JsonNode f : get("/api/admin/agenda?fecha=" + MANANA, admin()).cuerpo()) {
            assertThat(f.get("sedeSlug").asString()).isNotEqualTo(l.slug());
        }
    }

    @Test
    void elHistorialIncluyeLasCanceladasYSeFiltra() {
        Local l = local(8, 24);
        String codigoViva = reservar(l, MANANA, 10, 1).get("codigo").asString();
        Respuesta cancelada = reservar(l, MANANA, 12, 1);
        delete("/api/reservas/" + cancelada.get("codigo").asString(), null);

        String rango = "desde=" + MANANA + "&hasta=" + MANANA + "&sede=" + l.slug();
        Respuesta todas = get("/api/admin/historial?" + rango, admin());
        assertThat(todas.status()).isEqualTo(200);
        assertThat(todas.cuerpo().size()).isEqualTo(2);

        Respuesta soloCanceladas = get("/api/admin/historial?" + rango + "&estado=CANCELADA", admin());
        assertThat(soloCanceladas.cuerpo().size()).isEqualTo(1);
        assertThat(soloCanceladas.cuerpo().get(0).get("codigo").asString()).isEqualTo(cancelada.get("codigo").asString());

        Respuesta porCodigo = get("/api/admin/historial?" + rango + "&q=" + codigoViva.toLowerCase(), admin());
        assertThat(porCodigo.cuerpo().size()).isEqualTo(1);
        assertThat(get("/api/admin/historial?" + rango + "&q=987654321", admin()).cuerpo().size()).isEqualTo(2);
        assertThat(get("/api/admin/historial?" + rango + "&q=nadie", admin()).cuerpo().size()).isEqualTo(0);
    }

    @Test
    void elHistorialPideUnRangoValido() {
        assertThat(get("/api/admin/historial?desde=" + MANANA + "&hasta=" + MANANA.minusDays(1), admin()).status())
            .isEqualTo(400);
        assertThat(get("/api/admin/historial?desde=" + MANANA + "&hasta=" + MANANA.plusDays(200), admin()).status())
            .isEqualTo(400);
        assertThat(get("/api/admin/historial", admin()).status()).isEqualTo(400);
    }
}
