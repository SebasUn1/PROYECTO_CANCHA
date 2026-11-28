package com.cancha.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Bloquea horas de una cancha (mantenimiento, torneo): nadie puede reservarlas mientras dure. */
public record BloqueoRequest(
    @NotNull Long canchaId,
    @NotNull LocalDate fecha,
    @NotNull @Min(0) @Max(23) Integer hora,
    @Min(1) @Max(12) Integer duracion,
    @NotBlank @Size(max = 200) String motivo) {
}
