package com.cancha.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Una reserva que el administrador anota a mano (alguien llamó o llegó al local). Teléfono y correo son opcionales. */
public record AdminReservaRequest(
    @NotNull Long canchaId,
    @NotNull LocalDate fecha,
    @NotNull @Min(0) @Max(23) Integer hora,
    @Min(1) @Max(12) Integer duracion,
    @NotBlank @Size(max = 120) String nombre,
    @Pattern(regexp = "\\d{9}", message = "debe tener 9 dígitos") String telefono,
    @Email @Size(max = 160) String email,
    @Size(max = 300) String notas,
    @Pattern(regexp = "(?i)FUTBOL|VOLEY", message = "debe ser FUTBOL o VOLEY") String deporte) {
}
