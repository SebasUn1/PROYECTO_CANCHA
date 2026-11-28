package com.cancha.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.cancha.model.Reserva;

/**
 * Una reserva tal como la ve el cliente. {@code cliente} y {@code clienteEmail} solo
 * vienen llenos en la agenda del administrador; en "mis reservas" van en null.
 */
public record ReservaDto(Long id, Long canchaId, String canchaNombre, String canchaTipo, String sedeSlug,
                         String sedeNombre, String distrito, LocalDate fecha, int hora, BigDecimal precio,
                         String estado, boolean cancelable, boolean pasada, String cliente, String clienteEmail) {

    /** {@code pasada}: el turno ya empezó. Lo decide el servidor para no depender del reloj del navegador. */
    public static ReservaDto from(Reserva r, boolean cancelable, boolean pasada, boolean conCliente) {
        var cancha = r.getCancha();
        var sede = cancha.getSede();
        return new ReservaDto(r.getId(), cancha.getId(), cancha.getNombre(), cancha.getTipo().etiqueta(),
            sede.getSlug(), sede.getNombre(), sede.getDistrito(), r.getFecha(), r.getHora(), r.getPrecio(),
            r.getEstado().name(), cancelable, pasada, conCliente ? r.getUser().getName() : null,
            conCliente ? r.getUser().getEmail() : null);
    }
}
