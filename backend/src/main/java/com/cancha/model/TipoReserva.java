package com.cancha.model;

/**
 * Qué es una fila de {@code reservas}: la reserva de un cliente desde la web, una reserva
 * que el administrador anotó a mano (alguien llamó o llegó al local) o un bloqueo de horas
 * (mantenimiento, torneo). Los tres ocupan el horario igual, y por eso viven en la misma
 * tabla bajo el mismo índice único.
 */
public enum TipoReserva {
    CLIENTE,
    MANUAL,
    BLOQUEO
}
