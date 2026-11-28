package com.cancha.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    boolean existsByCanchaIdAndFechaAndHoraAndEstado(Long canchaId, LocalDate fecha, int hora, EstadoReserva estado);

    /** Los turnos ya tomados de varias canchas en un día: base de la grilla de horarios. */
    List<Reserva> findByCanchaIdInAndFechaAndEstado(Collection<Long> canchaIds, LocalDate fecha, EstadoReserva estado);

    List<Reserva> findByUserIdAndEstadoAndFechaGreaterThanEqual(Long userId, EstadoReserva estado, LocalDate desde);

    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede
        where r.user.id = :userId
        order by r.fecha desc, r.hora desc
        """)
    List<Reserva> delUsuario(@Param("userId") Long userId);

    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede join fetch r.user
        where r.id = :id
        """)
    Optional<Reserva> detalle(@Param("id") Long id);

    @Query("""
        select r from Reserva r
        join fetch r.cancha c join fetch c.sede s join fetch r.user
        where r.fecha = :fecha and r.estado = com.cancha.model.EstadoReserva.CONFIRMADA
        order by s.id, c.id, r.hora
        """)
    List<Reserva> agendaDelDia(@Param("fecha") LocalDate fecha);
}
