package com.cancha.integracion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Registro, login y token: lo primero que toca cualquier persona. Úsalo de modelo
 * para los tests de cada funcionalidad nueva (llamadas HTTP reales + PostgreSQL real).
 */
class AutenticacionTest extends IntegracionTest {

    @Test
    void elRegistroSiempreCreaUnUsuarioComun() {
        Respuesta r = post("/api/auth/register", null, """
            {"name": "Nueva Persona", "email": "%s", "password": "%s"}
            """.formatted(correoUnico("rol"), CLAVE));
        assertThat(r.status()).isEqualTo(201);
        assertThat(r.get("user").get("role").asString()).isEqualTo("USER");
    }

    @Test
    void unaClaveCortaSeRechazaConMensaje() {
        Respuesta r = post("/api/auth/register", null, """
            {"name": "Clave Corta", "email": "%s", "password": "123"}
            """.formatted(correoUnico("corta")));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.get("error").asString()).contains("password");
    }

    @Test
    void elCorreoNoDistingueMayusculasNiEspacios() {
        Usuario u = usuario("Eva Mayusculas");
        Respuesta duplicado = post("/api/auth/register", null, """
            {"name": "Eva Otra", "email": "%s", "password": "%s"}
            """.formatted(u.email().toUpperCase(), CLAVE));
        assertThat(duplicado.status()).isEqualTo(400);

        Respuesta login = post("/api/auth/login", null,
            "{\"email\": \"  %s \", \"password\": \"%s\"}".formatted(u.email().toUpperCase(), CLAVE));
        assertThat(login.status()).isEqualTo(200);
        assertThat(login.get("user").get("id").asLong()).isEqualTo(u.id());
    }

    @Test
    void unaClaveIncorrectaOUnTokenFalsoDan401() {
        Usuario u = usuario("Luis Clave");
        assertThat(post("/api/auth/login", null,
            "{\"email\": \"%s\", \"password\": \"otra-clave\"}".formatted(u.email())).status()).isEqualTo(401);
        assertThat(get("/api/auth/me", new Usuario(u.id(), u.nombre(), u.email(), "no.es.un-token")).status()).isEqualTo(401);
        assertThat(get("/api/auth/me", u).get("email").asString()).isEqualTo(u.email());
    }

    @Test
    void sinTokenUnaRutaProtegidaDa401EnJson() {
        Respuesta r = get("/api/auth/me", null);
        assertThat(r.status()).isEqualTo(401);
        assertThat(r.get("error").asString()).isEqualTo("No autenticado");
    }

    @Test
    void elAdminSePromuevePorSql() {
        Usuario a = admin("Ada Admin");
        assertThat(get("/api/auth/me", a).get("role").asString()).isEqualTo("ADMIN");
    }

    @Test
    void elLoginFrenaAQuienPruebaClavesSinDejarAfueraALaPersonaReal() {
        Usuario victima = usuario("Vera Victima");
        String malo = "{\"email\": \"%s\", \"password\": \"adivinando\"}".formatted(victima.email());
        String bueno = "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(victima.email(), CLAVE);
        String atacante = "203.0.113.66";

        for (int i = 0; i < 10; i++) {
            assertThat(postDesde(atacante, "/api/auth/login", malo).status()).isEqualTo(401);
        }
        assertThat(postDesde(atacante, "/api/auth/login", bueno).status())
            .as("el atacante queda frenado aunque acierte, hasta que pase el minuto").isEqualTo(429);
        assertThat(postDesde("198.51.100.20", "/api/auth/login", bueno).status())
            .as("la dueña de la cuenta, desde su IP, sigue entrando").isEqualTo(200);
    }
}
