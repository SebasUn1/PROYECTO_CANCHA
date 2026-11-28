package com.cancha.model;

/**
 * Una reserva cancelada no se borra: queda de historial y libera el turno (el índice
 * único de la base solo considera las CONFIRMADA).
 */
public enum EstadoReserva {
    CONFIRMADA,
    CANCELADA
}
