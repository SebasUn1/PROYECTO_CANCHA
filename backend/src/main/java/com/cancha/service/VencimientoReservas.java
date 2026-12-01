package com.cancha.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cada minuto libera los horarios de reservas que no recibieron pago a tiempo. Aunque la
 * tarea tarde, nadie se ve afectado: la grilla ya ignora las pendientes vencidas y apartar
 * un horario las expira antes de revisar. Esto solo deja el historial al día.
 */
@Component
class VencimientoReservas {

    private static final Logger log = LoggerFactory.getLogger(VencimientoReservas.class);

    private final ReservaService reservaService;

    VencimientoReservas(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    void liberarVencidas() {
        try {
            int n = reservaService.expirarVencidas();
            if (n > 0) {
                log.info("{} horas de reservas sin pago quedaron libres", n);
            }
        } catch (RuntimeException e) {
            // Un fallo puntual (la BD en reinicio, por ejemplo) no debe matar la tarea: se reintenta en un minuto.
            log.warn("No se pudieron expirar las reservas vencidas: {}", e.toString());
        }
    }
}
