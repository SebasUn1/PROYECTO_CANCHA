package com.cancha.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.cancha.dto.ReservaDto;

/** El correo se arma sin red: lo importante es el contenido y que lo escrito por el cliente no se inyecte. */
class EmailServiceTest {

    private static ReservaDto reserva(String estado, Instant venceEn) {
        return new ReservaDto(1L, "RES-ABCD2345", "CLIENTE", 3L, "Cancha 1", "Fútbol 7", "surco", "Sede Surco",
            "Surco", "999111222", LocalDate.of(2026, 11, 29), 7, 2, new BigDecimal("230.00"), estado, true,
            false, Instant.now(), venceEn, "FUTBOL", null, null, null, null);
    }

    private static ReservaDto reserva() {
        return reserva("CONFIRMADA", null);
    }

    @Test
    void siFaltaElPagoElCorreoDaLasInstruccionesYElLimite() {
        // 2026-11-29 20:30 UTC son las 15:30 en Lima (UTC-5): el correo debe decir la hora local.
        ReservaDto pendiente = reserva("PENDIENTE", Instant.parse("2026-11-29T20:30:00Z"));
        String html = EmailService.construirHtml(pendiente, "Ana", "https://app.example.com");
        assertThat(html).contains("¡Reserva registrada!")
            .contains("Instrucciones de pago")
            .contains("hasta las <strong>15:30</strong>")
            .contains("https://wa.me/51999111222?text=")
            .contains("RES-ABCD2345")
            .doesNotContain("¡Reserva confirmada!");
    }

    @Test
    void elEnlaceDeWhatsAppAgregaElCodigoDePaisSoloSiFalta() {
        assertThat(EmailService.enlaceWhatsApp(reserva())).startsWith("https://wa.me/51999111222?text=Hola");
        ReservaDto conPrefijo = new ReservaDto(1L, "RES-ABCD2345", "CLIENTE", 3L, "Cancha 1", "Fútbol 7", "surco",
            "Sede Surco", "Surco", "+51 900 000 001", LocalDate.of(2026, 11, 29), 7, 1, new BigDecimal("70"),
            "PENDIENTE", true, false, Instant.now(), null, "FUTBOL", null, null, null, null);
        assertThat(EmailService.enlaceWhatsApp(conPrefijo)).startsWith("https://wa.me/51900000001?text=");
    }

    @Test
    void elCorreoLleva_elCodigo_laFechaEnEspanol_yElEnlace() {
        String html = EmailService.construirHtml(reserva(), "Sebastián", "https://app.example.com");
        assertThat(html).contains("RES-ABCD2345")
            .contains("domingo 29 de noviembre de 2026, 07:00 a 09:00")
            .contains("2 horas")
            .contains("S/ 230")
            .contains("https://app.example.com/reserva/RES-ABCD2345")
            .contains("999111222");
    }

    @Test
    void elNombreDelClienteNoSeInyectaComoHtml() {
        String html = EmailService.construirHtml(reserva(), "<script>alert(1)</script>", "https://app.example.com");
        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;");
    }

    @Test
    void sinConfigurarNoEnviaNada() {
        EmailService sinClave = new EmailService("", "", "Cancha Viva", "http://localhost:3000");
        assertThat(sinClave.configurado()).isFalse();
        // No debe lanzar ni intentar conectarse.
        sinClave.enviarConfirmacion(reserva(), "Ana", "ana@test.cancha");
    }
}
