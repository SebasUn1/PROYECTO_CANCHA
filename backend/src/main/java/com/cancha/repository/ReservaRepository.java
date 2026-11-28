package com.cancha.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    boolean existsByCanchaIdAndFechaAndHoraAndEstado(Long canchaId, LocalDate fecha, int hora, EstadoReserva estado);

    boolean existsByCodigo(String codigo);

    /** Los turnos ya tomados de varias canchas en un día: base de la grilla de horarios. */
    List<Reserva> findByCanchaIdInAndFechaAndEstado(Collection<Long> canchaIds, LocalDate fecha, EstadoReserva estado);

    /** Las reservas pendientes de una persona: sin cuenta, se la identifica por su correo. */
    List<Reserva> findByEmailContactoAndEstadoAndFechaGreaterThanEqual(String email, EstadoReserva estado,
                                                                       LocalDate desde);

    /** Todas las horas de una reserva, en orden, por su código. */
    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede
        where r.codigo = :codigo
        order by r.hora
        """)
    List<Reserva> delCodigo(@Param("codigo") String codigo);

    /** Todas las horas de una misma reserva, en orden. */
    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede
        where r.grupo = :grupo
        order by r.hora
        """)
    List<Reserva> delGrupo(@Param("grupo") UUID grupo);

    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede
        where r.id = :id
        """)
    Optional<Reserva> detalle(@Param("id") Long id);

    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede s
        where r.fecha = :fecha and r.estado = com.cancha.model.EstadoReserva.CONFIRMADA
        order by s.id, c.id, r.hora
        """)
    List<Reserva> agendaDelDia(@Param("fecha") LocalDate fecha);

    /** Todo lo de un rango de fechas, canceladas incluidas: base del historial. */
    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede s
        where r.fecha between :desde and :hasta
        order by r.fecha desc, s.id, c.id, r.hora
        """)
    List<Reserva> entre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
