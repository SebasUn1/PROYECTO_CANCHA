package com.cancha.repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    /** ¿Ese turno está tomado? Cuentan las reservas pendientes de pago y las confirmadas. */
    boolean existsByCanchaIdAndFechaAndHoraAndEstadoIn(Long canchaId, LocalDate fecha, int hora,
                                                       Collection<EstadoReserva> estados);

    boolean existsByCodigo(String codigo);

    /**
     * Los turnos tomados de varias canchas en un día: base de la grilla de horarios. Una
     * reserva pendiente solo cuenta mientras su plazo de pago no haya vencido.
     */
    @Query("""
        select r from Reserva r
        where r.cancha.id in :canchaIds and r.fecha = :fecha
          and (r.estado = com.cancha.model.EstadoReserva.CONFIRMADA
               or (r.estado = com.cancha.model.EstadoReserva.PENDIENTE and r.venceEn > :ahora))
        """)
    List<Reserva> ocupadas(@Param("canchaIds") Collection<Long> canchaIds, @Param("fecha") LocalDate fecha,
                           @Param("ahora") Instant ahora);

    /** Las reservas por jugar de una persona: sin cuenta, se la identifica por su correo. */
    List<Reserva> findByEmailContactoAndEstadoInAndFechaGreaterThanEqual(String email,
                                                                         Collection<EstadoReserva> estados,
                                                                         LocalDate desde);

    /**
     * Pasa a EXPIRADA lo pendiente cuyo plazo de pago venció; el índice único deja de contarlo.
     * No limpia el contexto de persistencia a propósito: quien lo llama ya cargó la cancha y la
     * sede, y soltarlas dejaría a la sede (carga perezosa) sin poder leerse.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
        update Reserva r set r.estado = com.cancha.model.EstadoReserva.EXPIRADA, r.venceEn = null
        where r.estado = com.cancha.model.EstadoReserva.PENDIENTE and r.venceEn <= :ahora
        """)
    int expirarVencidas(@Param("ahora") Instant ahora);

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
        where r.fecha = :fecha and r.estado in (com.cancha.model.EstadoReserva.CONFIRMADA,
                                                 com.cancha.model.EstadoReserva.PENDIENTE)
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
