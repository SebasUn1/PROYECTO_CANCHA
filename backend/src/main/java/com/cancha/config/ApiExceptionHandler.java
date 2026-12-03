package com.cancha.config;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /**
     * Una restricción de la base impidió la operación (clave foránea, UNIQUE,
     * NOT NULL). Sin este handler Spring devuelve un 500 pelado y la pantalla
     * muestra "Internal Server Error", que no le dice nada a quien lo ve.
     *
     * <p>El detalle técnico (nombre de la restricción, SQL) va solo al log: es
     * útil para quien depura y no tiene por qué viajar al navegador.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Operación rechazada por la base de datos: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error",
            "No se pudo completar la operación porque todavía hay información que depende de este registro. "
                + "Revisa lo que tiene asociado y vuelve a intentar."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    /**
     * Un archivo que supera el tope de {@code spring.servlet.multipart}. Lo corta
     * Spring antes de llegar al service, así que sin esto el mensaje sería el
     * genérico "Payload Too Large".
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleUploadTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
            .body(Map.of("error", "El archivo supera los 15 MB"));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> handleBadCredentials(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(NotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Map<String, String>> handleForbidden(ForbiddenException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<Map<String, String>> handleTooManyRequests(TooManyRequestsException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error", ex.getMessage()));
    }

    /** Un parámetro de la URL con formato inválido (por ejemplo, ?fecha=mañana). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", "Valor inválido en «" + ex.getName() + "»"));
    }

    /** Cuerpo ilegible: JSON malformado, tipo equivocado o encoding roto. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", "Cuerpo de la petición inválido"));
    }

    /** Cómo se llama cada campo en pantalla: la persona no sabe qué es "canchaId" ni "email". */
    private static final Map<String, String> CAMPOS = Map.ofEntries(
        Map.entry("email", "Correo"), Map.entry("telefono", "Teléfono"), Map.entry("nombre", "Nombre"),
        Map.entry("hora", "Hora"), Map.entry("duracion", "Duración"), Map.entry("fecha", "Fecha"),
        Map.entry("notas", "Notas"), Map.entry("precio", "Precio"), Map.entry("deporte", "Deporte"),
        Map.entry("motivo", "Motivo"), Map.entry("canchaId", "Cancha"), Map.entry("password", "Contraseña"));

    private static String nombreDelCampo(String campo) {
        return CAMPOS.getOrDefault(campo, campo);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(error -> nombreDelCampo(error.getField()) + ": " + error.getDefaultMessage())
            .orElse("Datos inválidos");
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }
}
