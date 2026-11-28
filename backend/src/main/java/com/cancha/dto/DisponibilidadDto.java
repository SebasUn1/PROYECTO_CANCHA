package com.cancha.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * La grilla de un día para una sede: por cada cancha, cada hora con su estado.
 * Estado: LIBRE, OCUPADA (ya reservada) o PASADA (la hora ya empezó o terminó).
 * No dice quién reservó: eso es información de otra persona.
 */
public record DisponibilidadDto(LocalDate fecha, List<DeCancha> canchas) {

    public record DeCancha(Long canchaId, List<Turno> horas) {
    }

    public record Turno(int hora, String estado, BigDecimal precio) {
    }
}
