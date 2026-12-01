package com.cancha.model;

/**
 * Ciclo de una reserva de la web: nace PENDIENTE (el cliente tiene un plazo para mandar su
 * comprobante de pago), el administrador la pasa a CONFIRMADA al verificarlo, y si el plazo
 * vence sin pago queda EXPIRADA. CANCELADA es lo que se desiste a mano. Nada se borra: queda
 * de historial. Solo PENDIENTE y CONFIRMADA ocupan el horario (índice único de la base).
 */
public enum EstadoReserva {
    PENDIENTE,
    CONFIRMADA,
    CANCELADA,
    EXPIRADA
}
