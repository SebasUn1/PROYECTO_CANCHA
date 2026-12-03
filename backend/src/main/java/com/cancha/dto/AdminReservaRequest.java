package com.cancha.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Una reserva que el administrador anota a mano (alguien llamó o llegó al local). Teléfono y correo son opcionales.
 * {@code precio} es el total y también es opcional: si falta se cobra la tarifa de la cancha; un evento sí lo exige. */
public record AdminReservaRequest(
    @NotNull Long canchaId,
    @NotNull LocalDate fecha,
    @NotNull @Min(0) @Max(23) Integer hora,
    @Min(1) @Max(12) Integer duracion,
    @NotBlank @Size(max = 120) String nombre,
    @Pattern(regexp = "\\d{9}", message = "debe tener 9 dígitos") String telefono,
    @Email @Pattern(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "debe tener un dominio válido, por ejemplo nombre@correo.com") @Size(max = 160) String email,
    @Size(max = 300) String notas,
    @Pattern(regexp = "(?i)FUTBOL|VOLEY|EVENTO", message = "debe ser FUTBOL, VOLEY o EVENTO") String deporte,
    @DecimalMin("0") @Digits(integer = 6, fraction = 2, message = "no puede pasar de 999999.99 ni tener más de 2 decimales") BigDecimal precio) {
}
