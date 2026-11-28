package com.cancha.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * El ingreso del administrador. No hay registro de clientes: el administrador lo crea
 * AdminInicial al arrancar. Llamadas HTTP reales + PostgreSQL real.
 */
class AutenticacionTest extends IntegracionTest {

    private static final String ADMIN = "admin@test.cancha";

    @Test
    void elAdministradorEntraYSuTokenLoIdentifica() {
        Usuario a = admin();
        Respuesta me = get("/api/auth/me", a);
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.get("email").asString()).isEqualTo(ADMIN);
        assertThat(me.get("role").asString()).isEqualTo("ADMIN");
    }

    @Test
    void noExisteElRegistroDeCuentas() {
        Respuesta r = post("/api/auth/register", null, """
            {"name": "Intruso", "email": "%s", "password": "una-clave-larga-123"}
            """.formatted(correoUnico("intruso")));
        assertThat(r.status()).isIn(404, 405);
        assertThat(get("/api/auth/existe?email=" + ADMIN, null).status()).isIn(401, 404);
    }

    @Test
    void elCorreoNoDistingueMayusculasNiEspacios() {
        Respuesta login = post("/api/auth/login", null,
            "{\"email\": \"  %s \", \"password\": \"%s\"}".formatted(ADMIN.toUpperCase(), CLAVE));
        assertThat(login.status()).isEqualTo(200);
    }

    @Test
    void unaClaveIncorrectaOUnTokenFalsoDan401() {
        assertThat(post("/api/auth/login", null,
            "{\"email\": \"%s\", \"password\": \"otra-clave\"}".formatted(ADMIN)).status()).isEqualTo(401);
        assertThat(post("/api/auth/login", null,
            "{\"email\": \"%s\", \"password\": \"%s\"}".formatted("nadie@test.cancha", CLAVE)).status())
            .isEqualTo(401);
        Usuario falso = new Usuario(1L, "Falso", ADMIN, "no.es.un-token");
        assertThat(get("/api/auth/me", falso).status()).isEqualTo(401);
    }

    @Test
    void sinTokenUnaRutaProtegidaDa401EnJson() {
        Respuesta r = get("/api/auth/me", null);
        assertThat(r.status()).isEqualTo(401);
        assertThat(r.get("error").asString()).isEqualTo("No autenticado");
        assertThat(get("/api/admin/agenda", null).status()).isEqualTo(401);
    }

    @Test
    void elLoginFrenaAQuienPruebaClavesSinDejarAfueraAlAdministrador() {
        String malo = "{\"email\": \"%s\", \"password\": \"adivinando\"}".formatted(ADMIN);
        String bueno = "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(ADMIN, CLAVE);
        String atacante = "203.0.113.66";

        for (int i = 0; i < 10; i++) {
            assertThat(postDesde(atacante, "/api/auth/login", malo).status()).isEqualTo(401);
        }
        assertThat(postDesde(atacante, "/api/auth/login", bueno).status())
            .as("el atacante queda frenado aunque acierte, hasta que pase el minuto").isEqualTo(429);
        assertThat(postDesde("198.51.100.20", "/api/auth/login", bueno).status())
            .as("el administrador, desde su IP, sigue entrando").isEqualTo(200);
    }
}
