package com.cancha.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lo que ganó el local en un mes. {@code total} suma solo lo ya confirmado como pagado;
 * {@code porCobrar} es lo que sigue pendiente de pago (puede vencer y no cobrarse).
 * Los bloqueos no suman: no cuestan nada.
 */
public record ContabilidadDto(String mes, List<Linea> lineas, int reservas, BigDecimal total,
                              int reservasPorCobrar, BigDecimal porCobrar) {

    /** Lo cobrado por un deporte (o por eventos): {@code deporte} es FUTBOL, VOLEY o EVENTO. */
    public record Linea(String deporte, String etiqueta, int reservas, int horas, BigDecimal total) {
    }
}
