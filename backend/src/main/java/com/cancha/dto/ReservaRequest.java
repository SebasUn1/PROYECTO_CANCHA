package com.cancha.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Pide un turno de una hora. {@code hora} es la hora de inicio (21 = 21:00 a 22:00). */
public record ReservaRequest(
    @NotNull Long canchaId,
    @NotNull LocalDate fecha,
    @NotNull @Min(0) @Max(23) Integer hora) {
}
