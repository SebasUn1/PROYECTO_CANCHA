package com.cancha.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cancha.dto.ContabilidadDto;
import com.cancha.model.Deporte;
import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;
import com.cancha.model.TipoReserva;
import com.cancha.repository.ReservaRepository;

/** Cuánto gana el local en un mes, separado por fútbol, vóley y eventos. */
@Service
public class ContabilidadService {

    private final ReservaRepository reservaRepository;
    private final Clock reloj;

    public ContabilidadService(ReservaRepository reservaRepository, Clock reloj) {
        this.reservaRepository = reservaRepository;
        this.reloj = reloj;
    }

    /** @param mes el mes a sumar; si falta, el actual en hora de Lima */
    @Transactional(readOnly = true)
    public ContabilidadDto mes(YearMonth mes) {
        YearMonth elegido = mes != null ? mes : YearMonth.now(reloj);
        Instant ahora = Instant.now(reloj);
        // Se cuenta por reserva y no por fila: una reserva de 3 horas son 3 filas con un mismo grupo.
        Map<UUID, List<Reserva>> grupos = new LinkedHashMap<>();
        for (Reserva r : reservaRepository.entre(elegido.atDay(1), elegido.atEndOfMonth())) {
            if (r.getTipo() != TipoReserva.BLOQUEO) {
                grupos.computeIfAbsent(r.getGrupo(), g -> new ArrayList<>()).add(r);
            }
        }

        Map<Deporte, int[]> conteo = new EnumMap<>(Deporte.class); // {reservas, horas}
        Map<Deporte, BigDecimal> sumas = new EnumMap<>(Deporte.class);
        for (Deporte d : Deporte.values()) {
            conteo.put(d, new int[2]);
            sumas.put(d, BigDecimal.ZERO);
        }
        int reservas = 0;
        int porCobrarN = 0;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal porCobrar = BigDecimal.ZERO;
        for (List<Reserva> filas : grupos.values()) {
            Reserva primera = filas.get(0);
            EstadoReserva estado = primera.estadoA(ahora);
            BigDecimal suma = filas.stream().map(Reserva::getPrecio).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (estado == EstadoReserva.CONFIRMADA) {
                Deporte d = primera.getDeporte();
                conteo.get(d)[0]++;
                conteo.get(d)[1] += filas.size();
                sumas.put(d, sumas.get(d).add(suma));
                reservas++;
                total = total.add(suma);
            } else if (estado == EstadoReserva.PENDIENTE) {
                porCobrarN++;
                porCobrar = porCobrar.add(suma);
            }
        }
        List<ContabilidadDto.Linea> lineas = new ArrayList<>();
        for (Deporte d : Deporte.values()) {
            lineas.add(new ContabilidadDto.Linea(d.name(), d.etiqueta(), conteo.get(d)[0], conteo.get(d)[1], sumas.get(d)));
        }
        return new ContabilidadDto(elegido.toString(), lineas, reservas, total, porCobrarN, porCobrar);
    }
}
