package com.cancha.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cancha.config.NotFoundException;
import com.cancha.dto.DisponibilidadDto;
import com.cancha.dto.SedeDto;
import com.cancha.model.Cancha;
import com.cancha.model.EstadoReserva;
import com.cancha.model.Sede;
import com.cancha.repository.ReservaRepository;
import com.cancha.repository.SedeRepository;

/** Lo público del negocio: qué sedes hay y qué horas están libres. No requiere sesión. */
@Service
@Transactional(readOnly = true)
public class SedeService {

    private final SedeRepository sedeRepository;
    private final ReservaRepository reservaRepository;
    private final Clock reloj;

    public SedeService(SedeRepository sedeRepository, ReservaRepository reservaRepository, Clock reloj) {
        this.sedeRepository = sedeRepository;
        this.reservaRepository = reservaRepository;
        this.reloj = reloj;
    }

    public List<SedeDto> listar() {
        return sedeRepository.findByActivaTrueOrderByIdAsc().stream().map(SedeDto::from).toList();
    }

    public SedeDto obtener(String slug) {
        return SedeDto.from(buscar(slug));
    }

    public DisponibilidadDto disponibilidad(String slug, LocalDate fecha) {
        Sede sede = buscar(slug);
        LocalDate dia = fecha != null ? fecha : LocalDate.now(reloj);
        List<Cancha> canchas = sede.getCanchasActivas();

        // Una sola consulta por sede y día, no una por cancha ni por hora.
        Set<String> ocupadas = new HashSet<>();
        if (!canchas.isEmpty()) {
            reservaRepository
                .findByCanchaIdInAndFechaAndEstado(canchas.stream().map(Cancha::getId).toList(), dia,
                    EstadoReserva.CONFIRMADA)
                .forEach(r -> ocupadas.add(r.getCancha().getId() + ":" + r.getHora()));
        }

        LocalDateTime ahora = LocalDateTime.now(reloj);
        var resultado = canchas.stream().map(c -> {
            var horas = IntStream.range(sede.getHoraApertura(), sede.getHoraCierre()).mapToObj(h -> {
                boolean pasada = LocalDateTime.of(dia, java.time.LocalTime.of(h, 0)).compareTo(ahora) <= 0;
                String estado = pasada ? "PASADA" : ocupadas.contains(c.getId() + ":" + h) ? "OCUPADA" : "LIBRE";
                return new DisponibilidadDto.Turno(h, estado, c.precioPara(h));
            }).toList();
            return new DisponibilidadDto.DeCancha(c.getId(), horas);
        }).toList();

        return new DisponibilidadDto(dia, resultado);
    }

    private Sede buscar(String slug) {
        return sedeRepository.findBySlugAndActivaTrue(slug)
            .orElseThrow(() -> new NotFoundException("No encontramos esa sede"));
    }
}
