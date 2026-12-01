package com.cancha.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;

/**
 * Una reserva tal como la ve quien la pide. Si dura varias horas, {@code hora} es la de
 * inicio, {@code duracion} cuántas son y {@code precio} el total. Los datos de contacto
 * ({@code cliente}, {@code clienteEmail}, {@code clienteTelefono}, {@code notas}) solo
 * vienen llenos para el administrador; para el cliente, que entra con su código, van en
 * null. {@code sedeTelefono} es el número al que llamar o escribir por WhatsApp para mandar
 * el comprobante de pago o acordar un cambio o una devolución. {@code venceEn} es el límite
 * para pagar y solo viene con valor si el estado es PENDIENTE. {@code deporte} es FUTBOL o VOLEY.
 */
public record ReservaDto(Long id, String codigo, String tipo, Long canchaId, String canchaNombre,
                         String canchaTipo, String sedeSlug, String sedeNombre, String distrito,
                         String sedeTelefono, LocalDate fecha, int hora, int duracion, BigDecimal precio,
                         String estado, boolean cancelable, boolean pasada, Instant creadaEn, Instant venceEn,
                         String deporte, String cliente, String clienteEmail, String clienteTelefono, String notas) {

    /**
     * @param filas las horas de UNA misma reserva, ordenadas por hora (no vacía)
     * @param estado el estado real ahora (una pendiente vencida llega como EXPIRADA)
     * @param pasada el turno ya empezó: lo decide el servidor para no depender del reloj del navegador
     */
    public static ReservaDto from(List<Reserva> filas, EstadoReserva estado, boolean cancelable, boolean pasada,
                                  boolean conCliente) {
        Reserva r = filas.get(0);
        var cancha = r.getCancha();
        var sede = cancha.getSede();
        BigDecimal total = filas.stream().map(Reserva::getPrecio).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ReservaDto(r.getId(), r.getCodigo(), r.getTipo().name(), cancha.getId(), cancha.getNombre(),
            cancha.getTipo().etiqueta(), sede.getSlug(), sede.getNombre(), sede.getDistrito(), sede.getTelefono(),
            r.getFecha(), r.getHora(), filas.size(), total, estado.name(), cancelable, pasada,
            r.getCreatedAt(), estado == EstadoReserva.PENDIENTE ? r.getVenceEn() : null,
            r.getDeporte().name(),
            conCliente ? r.getNombreContacto() : null,
            conCliente ? r.getEmailContacto() : null, conCliente ? r.getTelefonoContacto() : null,
            conCliente ? r.getNotas() : null);
    }
}
