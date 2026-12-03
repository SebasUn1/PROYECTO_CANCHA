package com.cancha.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Cambia una reserva ya confirmada (o ya jugada): cuántas horas duró y/o cuánto se cobró en total.
 * Sirve para alargar un partido, o para un descuento o un ajuste. Al menos un campo es obligatorio.
 */
public record EditarReservaRequest(
    @Min(1) @Max(12) Integer duracion,
    @DecimalMin("0") @Digits(integer = 6, fraction = 2, message = "no puede pasar de 999999.99 ni tener más de 2 decimales") BigDecimal precio) {
}
