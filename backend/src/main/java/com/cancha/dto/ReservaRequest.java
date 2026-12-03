package com.cancha.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Pide uno o varios turnos seguidos, sin cuenta. {@code hora} es la hora de inicio
 * (21 = 21:00) y {@code duracion} las horas que dura (1 a 3; si falta, 1).
 */
public record ReservaRequest(
    @NotNull Long canchaId,
    @NotNull LocalDate fecha,
    @NotNull @Min(0) @Max(23) Integer hora,
    @Min(1) @Max(3) Integer duracion,
    @NotBlank @Size(max = 120) String nombre,
    @NotBlank @Email @Pattern(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "debe tener un dominio válido, por ejemplo nombre@correo.com") @Size(max = 160) String email,
    @NotBlank @Pattern(regexp = "\\d{9}", message = "debe tener 9 dígitos") String telefono,
    @Size(max = 300) String notas,
    @Pattern(regexp = "(?i)FUTBOL|VOLEY", message = "debe ser FUTBOL o VOLEY") String deporte) {
}
