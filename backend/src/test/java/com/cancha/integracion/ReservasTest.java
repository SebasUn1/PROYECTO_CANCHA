package com.cancha.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/**
 * Sedes, horarios libres y reservas. Cada test crea su propia sede con SQL en vez de
 * usar los datos de demostración (V3), así que siguen pasando si esos datos cambian.
 * Las fechas son "mañana" en Lima, la zona del negocio, para no depender de la hora
 * a la que corre el test.
 */
class ReservasTest extends IntegracionTest {

    private static final LocalDate MANANA = LocalDate.now(ZoneId.of("America/Lima")).plusDays(1);

    private record Local(String slug, Long canchaId) {
    }

    /** Una sede con una cancha F7 (S/ 70 de día, S/ 110 desde las 18:00). */
    private Local local(int apertura, int cierre) {
        String slug = "test-" + UUID.randomUUID().toString().substring(0, 8);
        Long sedeId = jdbc.queryForObject("""
            insert into sedes (slug, nombre, distrito, direccion, hora_apertura, hora_cierre, hora_noche)
            values (?, ?, 'Distrito de prueba', 'Av. Prueba 1', ?, ?, 18) returning id
            """, Long.class, slug, "Sede " + slug, apertura, cierre);
        Long canchaId = jdbc.queryForObject("""
            insert into canchas (sede_id, nombre, tipo, techada, precio_dia, precio_noche)
            values (?, 'Cancha de prueba', 'F7', false, 70, 110) returning id
            """, Long.class, sedeId);
        return new Local(slug, canchaId);
    }

    private static String pedido(Long canchaId, LocalDate fecha, int hora) {
        return "{\"canchaId\": %d, \"fecha\": \"%s\", \"hora\": %d}".formatted(canchaId, fecha, hora);
    }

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
        Usuario ana = usuario("Ana Grilla");
        assertThat(post("/api/reservas", ana, pedido(l.canchaId(), MANANA, 20)).status()).isEqualTo(201);

        Respuesta r = get("/api/sedes/" + l.slug() + "/disponibilidad?fecha=" + MANANA, null);
        assertThat(r.status()).isEqualTo(200);
        JsonNode horas = r.get("canchas").get(0).get("horas");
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
    void reservarPideSesion() {
        Local l = local(8, 24);
        assertThat(post("/api/reservas", null, pedido(l.canchaId(), MANANA, 20)).status()).isEqualTo(401);
        assertThat(get("/api/reservas/mias", null).status()).isEqualTo(401);
    }

    @Test
    void dosPersonasNoPuedenTenerElMismoTurno() {
        Local l = local(8, 24);
        Usuario ana = usuario("Ana Primera");
        Usuario beto = usuario("Beto Segundo");

        Respuesta primera = post("/api/reservas", ana, pedido(l.canchaId(), MANANA, 21));
        assertThat(primera.status()).isEqualTo(201);
        assertThat(primera.get("estado").asString()).isEqualTo("CONFIRMADA");
        assertThat(primera.get("precio").asDouble()).isEqualTo(110.0);
        assertThat(primera.get("cliente").isNull()).isTrue();

        Respuesta segunda = post("/api/reservas", beto, pedido(l.canchaId(), MANANA, 21));
        assertThat(segunda.status()).isEqualTo(400);
        assertThat(segunda.get("error").asString()).contains("ya fue reservado");
    }

    @Test
    void noSeReservaFueraDeHorarioNiEnElPasadoNiMuyLejos() {
        Local l = local(8, 23);
        Usuario u = usuario("Ursula Reglas");

        Respuesta temprano = post("/api/reservas", u, pedido(l.canchaId(), MANANA, 7));
        assertThat(temprano.status()).isEqualTo(400);
        assertThat(temprano.get("error").asString()).contains("horario de atención");
        // Cierra a las 23:00: el último turno empieza a las 22:00.
        assertThat(post("/api/reservas", u, pedido(l.canchaId(), MANANA, 23)).status()).isEqualTo(400);

        Respuesta ayer = post("/api/reservas", u, pedido(l.canchaId(), MANANA.minusDays(2), 20));
        assertThat(ayer.get("error").asString()).contains("ya pasó");

        Respuesta lejos = post("/api/reservas", u, pedido(l.canchaId(), MANANA.plusDays(40), 20));
        assertThat(lejos.get("error").asString()).contains("30 días");

        assertThat(post("/api/reservas", u, "{\"canchaId\": %d, \"fecha\": \"%s\"}".formatted(l.canchaId(), MANANA))
            .status()).isEqualTo(400);
        assertThat(post("/api/reservas", u, pedido(999999L, MANANA, 20)).status()).isEqualTo(404);
    }

    @Test
    void unaHoraQueYaEmpezoHoyNoSeReserva() {
        // Sede abierta las 24 horas: la hora 0 de hoy ya empezó a cualquier hora del día.
        Local l = local(0, 24);
        Usuario u = usuario("Hugo Hoy");
        Respuesta r = post("/api/reservas", u, pedido(l.canchaId(), LocalDate.now(ZoneId.of("America/Lima")), 0));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.get("error").asString()).contains("ya empezó");
    }

    @Test
    void unaPersonaTieneUnTopeDeReservasPendientes() {
        Local l = local(0, 24);
        Usuario u = usuario("Tomas Tope");
        for (int hora = 10; hora < 15; hora++) {
            assertThat(post("/api/reservas", u, pedido(l.canchaId(), MANANA, hora)).status()).isEqualTo(201);
        }
        Respuesta sexta = post("/api/reservas", u, pedido(l.canchaId(), MANANA, 15));
        assertThat(sexta.status()).isEqualTo(400);
        assertThat(sexta.get("error").asString()).contains("reservas pendientes");
    }

    @Test
    void cancelarLiberaElTurnoYSoloLoHaceSuDuenoOUnAdmin() {
        Local l = local(8, 24);
        Usuario ana = usuario("Ana Dueña");
        Usuario beto = usuario("Beto Ajeno");
        Usuario admin = admin("Admin Cancelador");

        Long id = post("/api/reservas", ana, pedido(l.canchaId(), MANANA, 19)).get("id").asLong();

        assertThat(delete("/api/reservas/" + id, beto).status()).isEqualTo(403);
        assertThat(delete("/api/reservas/" + id, null).status()).isEqualTo(401);

        Respuesta cancelada = delete("/api/reservas/" + id, ana);
        assertThat(cancelada.status()).isEqualTo(200);
        assertThat(cancelada.get("estado").asString()).isEqualTo("CANCELADA");
        assertThat(delete("/api/reservas/" + id, ana).status()).isEqualTo(400);

        // El turno quedó libre: otra persona puede tomarlo.
        Respuesta libre = get("/api/sedes/" + l.slug() + "/disponibilidad?fecha=" + MANANA, null);
        assertThat(libre.get("canchas").get(0).get("horas").get(11).get("estado").asString()).isEqualTo("LIBRE");
        Long idBeto = post("/api/reservas", beto, pedido(l.canchaId(), MANANA, 19)).get("id").asLong();

        // Un administrador sí puede cancelar la reserva de otra persona.
        assertThat(delete("/api/reservas/" + idBeto, admin).status()).isEqualTo(200);
        assertThat(delete("/api/reservas/999999", ana).status()).isEqualTo(404);
    }

    @Test
    void misReservasSoloMuestraLasPropias() {
        Local l = local(8, 24);
        Usuario ana = usuario("Ana Mias");
        Usuario beto = usuario("Beto Otras");
        post("/api/reservas", ana, pedido(l.canchaId(), MANANA, 10));
        post("/api/reservas", beto, pedido(l.canchaId(), MANANA, 11));

        Respuesta r = get("/api/reservas/mias", ana);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.cuerpo().size()).isEqualTo(1);
        assertThat(r.cuerpo().get(0).get("hora").asInt()).isEqualTo(10);
        assertThat(r.cuerpo().get(0).get("cancelable").asBoolean()).isTrue();
        assertThat(r.cuerpo().get(0).get("pasada").asBoolean()).isFalse();
    }

    @Test
    void laAgendaDelDiaEsSoloParaAdministradores() {
        Local l = local(8, 24);
        Usuario ana = usuario("Ana Agenda");
        Usuario admin = admin("Admin Agenda");
        post("/api/reservas", ana, pedido(l.canchaId(), MANANA, 22));

        assertThat(get("/api/admin/agenda?fecha=" + MANANA, ana).status()).isEqualTo(403);
        assertThat(get("/api/admin/agenda?fecha=" + MANANA, null).status()).isEqualTo(401);

        Respuesta r = get("/api/admin/agenda?fecha=" + MANANA, admin);
        assertThat(r.status()).isEqualTo(200);
        boolean estaAna = false;
        for (JsonNode reserva : r.cuerpo()) {
            estaAna |= "Ana Agenda".equals(reserva.get("cliente").asString())
                && reserva.get("sedeSlug").asString().equals(l.slug());
        }
        assertThat(estaAna).isTrue();
    }
}
