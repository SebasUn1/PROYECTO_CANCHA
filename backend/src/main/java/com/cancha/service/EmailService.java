package com.cancha.service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.cancha.dto.ReservaDto;

import jakarta.annotation.PreDestroy;
import tools.jackson.databind.json.JsonMapper;

/**
 * Manda el correo de la reserva con su código: primero "registrada, envía tu comprobante" y,
 * cuando el administrador confirma el pago, "confirmada". Usa la API HTTP de Brevo
 * (https://developers.brevo.com): sin dependencias nuevas y sin abrir puertos SMTP, que
 * los hosts gratuitos suelen bloquear.
 *
 * <p>Si no hay {@code BREVO_API_KEY} y {@code EMAIL_REMITENTE} no se envía nada y la
 * reserva funciona igual: el código también se muestra en pantalla. El envío es asíncrono
 * y un fallo solo se registra; el correo es un aviso, no parte de la reserva.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String URL_BREVO = "https://api.brevo.com/v3/smtp/email";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    /** La hora que se le muestra al cliente es la del negocio, no la del servidor. */
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final String[] DIAS = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};
    private static final String[] MESES = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
        "septiembre", "octubre", "noviembre", "diciembre"};

    private final String apiKey;
    private final String remitente;
    private final String nombreRemitente;
    private final String urlPublica;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    // Pocos hilos a propósito: es un aviso, y un tope evita que una ráfaga de reservas abra cientos de conexiones.
    private final ExecutorService ejecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "correo");
        t.setDaemon(true);
        return t;
    });

    public EmailService(
        @Value("${app.email.api-key:}") String apiKey,
        @Value("${app.email.remitente:}") String remitente,
        @Value("${app.email.nombre-remitente:Cancha Viva}") String nombreRemitente,
        @Value("${app.url-publica:http://localhost:3000}") String urlPublica) {
        this.apiKey = apiKey;
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
        // Sin barra final, para poder armar "{url}/reserva/CODIGO".
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
        if (!configurado()) {
            log.info("Correo sin configurar (BREVO_API_KEY / EMAIL_REMITENTE): no se enviarán confirmaciones.");
        }
    }

    public boolean configurado() {
        return !apiKey.isBlank() && !remitente.isBlank();
    }

    /** Encola el correo y vuelve enseguida. */
    public void enviarConfirmacion(ReservaDto reserva, String nombre, String email) {
        if (!configurado() || email == null || email.isBlank()) {
            return;
        }
        ejecutor.submit(() -> {
            try {
                String asunto = "PENDIENTE".equals(reserva.estado())
                    ? "Reserva registrada " + reserva.codigo() + ": envía tu comprobante - " + reserva.sedeNombre()
                    : "Reserva confirmada " + reserva.codigo() + " - " + reserva.sedeNombre();
                enviar(email, nombre, asunto, construirHtml(reserva, nombre, urlPublica));
            } catch (Exception e) {
                // Nunca se imprime el correo del cliente en el log.
                log.warn("No se pudo enviar el correo de la reserva {}: {}", reserva.codigo(), e.toString());
            }
        });
    }

    private void enviar(String email, String nombre, String asunto, String html) throws Exception {
        String cuerpo = JSON.writeValueAsString(Map.of(
            "sender", Map.of("name", nombreRemitente, "email", remitente),
            "to", List.of(Map.of("email", email, "name", nombre)),
            "subject", asunto,
            "htmlContent", html));
        HttpRequest peticion = HttpRequest.newBuilder(URI.create(URL_BREVO))
            .timeout(Duration.ofSeconds(10))
            .header("api-key", apiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
            .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        if (respuesta.statusCode() / 100 != 2) {
            throw new IllegalStateException("Brevo respondió " + respuesta.statusCode());
        }
    }

    @PreDestroy
    void cerrar() {
        ejecutor.shutdown();
    }

    /** "domingo 29 de noviembre de 2026": sin depender de los datos de idioma del JRE. */
    static String fechaLarga(LocalDate fecha) {
        DayOfWeek d = fecha.getDayOfWeek();
        return DIAS[d.getValue() - 1] + " " + fecha.getDayOfMonth() + " de " + MESES[fecha.getMonthValue() - 1]
            + " de " + fecha.getYear();
    }

    private static String hora(int h) {
        return "%02d:00".formatted(h % 24);
    }

    /**
     * El HTML del correo. Todo lo que escribió el cliente (nombre) se escapa: sin eso, un
     * nombre con etiquetas se inyectaría en un correo que sale con la marca del negocio.
     */
    static String construirHtml(ReservaDto r, String nombre, String urlPublica) {
        String enlace = HtmlUtils.htmlEscape(urlPublica + "/reserva/" + r.codigo());
        String telefono = r.sedeTelefono() == null ? "" : HtmlUtils.htmlEscape(r.sedeTelefono());
        boolean porPagar = "PENDIENTE".equals(r.estado());
        String titulo = porPagar ? "¡Reserva registrada!" : "¡Reserva confirmada!";
        String intro = porPagar ? "Tu horario está apartado, pero falta tu pago. Estos son los detalles:"
            : "Recibimos tu pago y tu reserva está confirmada. Estos son los detalles:";
        String aviso;
        if (porPagar) {
            // Sin límite visible no hay urgencia: se dice hasta cuándo, en hora de Lima.
            String limite = r.venceEn() == null ? "" : " hasta las <strong>"
                + DateTimeFormatter.ofPattern("HH:mm").format(r.venceEn().atZone(LIMA)) + "</strong>";
            String whatsapp = telefono.isEmpty() ? "" : "<li>Envía tu comprobante por WhatsApp al <strong>" + telefono
                + "</strong> (<a href=\"" + HtmlUtils.htmlEscape(enlaceWhatsApp(r)) + "\">abrir WhatsApp</a>).</li>";
            aviso = """
                <div style="background:#fff3cd;border-left:4px solid #e0a800;padding:10px 12px;margin:14px 0">
                  <strong>Instrucciones de pago</strong>
                  <ol style="margin:8px 0 0;padding-left:20px">
                    <li>Tienes tiempo%s para pagar. Si no, el horario se libera.</li>
                    %s
                    <li>Un administrador confirmará tu reserva y te avisaremos por correo.</li>
                  </ol>
                </div>
                """.formatted(limite, whatsapp);
        } else {
            aviso = """
                <p style="background:#fff3cd;border-left:4px solid #e0a800;padding:10px 12px">
                  <strong>Guarda tu número de reserva.</strong> Con él puedes ver o cancelar tu reserva.
                </p>
                """;
        }
        String llamar = telefono.isEmpty() ? "" : "<p>¿Necesitas cancelar o cambiar algo? Llama al administrador al <strong>"
            + telefono + "</strong>; si ya pagaste, ahí se acuerda la devolución.</p>";
        String fila = "<tr><td style=\"padding:6px 0;color:#555\">%s</td><td style=\"padding:6px 0;font-weight:bold\">%s</td></tr>";
        return """
            <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#222">
              <div style="background:#0d3a26;color:#fff;padding:22px;text-align:center;border-radius:8px 8px 0 0">
                <h1 style="margin:0;font-size:24px">%s</h1>
              </div>
              <div style="padding:22px;border:1px solid #ddd;border-top:0;border-radius:0 0 8px 8px">
                <p>Hola <strong>%s</strong>,</p>
                <p>%s</p>
                <table style="width:100%%;background:#f4f7f2;padding:12px;border-radius:6px">
                  %s%s%s%s%s%s%s
                </table>
                %s
                %s
                <p style="text-align:center;margin:24px 0">
                  <a href="%s" style="background:#1a7a46;color:#fff;padding:12px 22px;border-radius:6px;text-decoration:none;font-weight:bold">Ver detalles de mi reserva</a>
                </p>
                <p style="text-align:center;font-size:13px"><a href="%s" style="color:#a5161f">Desistir de mi reserva</a></p>
              </div>
            </div>
            """.formatted(
            titulo,
            HtmlUtils.htmlEscape(nombre),
            intro,
            fila.formatted("Número de reserva", HtmlUtils.htmlEscape(r.codigo())),
            fila.formatted("Cancha", HtmlUtils.htmlEscape(r.canchaNombre() + " (" + r.canchaTipo() + ")")),
            fila.formatted("Deporte", HtmlUtils.htmlEscape(com.cancha.model.Deporte.desde(r.deporte()).etiqueta())),
            fila.formatted("Sede", HtmlUtils.htmlEscape(r.sedeNombre())),
            fila.formatted("Fecha y hora", fechaLarga(r.fecha()) + ", " + hora(r.hora()) + " a "
                + hora(r.hora() + r.duracion())),
            fila.formatted("Duración", r.duracion() + (r.duracion() == 1 ? " hora" : " horas")),
            fila.formatted("Precio total", "S/ " + r.precio().stripTrailingZeros().toPlainString()),
            aviso, llamar, enlace, enlace);
    }

    /**
     * El enlace que abre WhatsApp con el mensaje del comprobante ya escrito. El número de la
     * sede se guarda como la gente lo escribe ("+51 900 000 001", o 9 dígitos): se deja en
     * dígitos con el código de país, que es lo que pide wa.me.
     */
    static String enlaceWhatsApp(ReservaDto r) {
        String digitos = r.sedeTelefono() == null ? "" : r.sedeTelefono().replaceAll("\\D", "");
        if (digitos.length() == 9) {
            digitos = "51" + digitos;
        }
        String mensaje = "Hola, te envío el comprobante de pago de mi reserva " + r.codigo() + " ("
            + r.canchaNombre() + ", " + r.fecha().getDayOfMonth() + "/" + r.fecha().getMonthValue() + ", "
            + hora(r.hora()) + " a " + hora(r.hora() + r.duracion()) + ").";
        return "https://wa.me/" + digitos + "?text=" + URLEncoder.encode(mensaje, StandardCharsets.UTF_8).replace("+", "%20");
    }

}
