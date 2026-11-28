package com.cancha.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cancha.config.ForbiddenException;
import com.cancha.config.NotFoundException;
import com.cancha.dto.ReservaDto;
import com.cancha.dto.ReservaRequest;
import com.cancha.model.Cancha;
import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;
import com.cancha.model.Role;
import com.cancha.model.Sede;
import com.cancha.model.User;
import com.cancha.repository.CanchaRepository;
import com.cancha.repository.ReservaRepository;
import com.cancha.repository.UserRepository;

/**
 * Las reglas de las reservas. Aquí viven los permisos (quién puede cancelar qué) y
 * las reglas de negocio: el frontend solo las refleja, nunca las decide.
 */
@Service
@Transactional
public class ReservaService {

    /** Cuántos días hacia adelante se puede reservar. */
    static final int DIAS_ADELANTE = 30;
    /** Cuántas reservas pendientes puede tener una persona a la vez (sin pago, evita acaparar). */
    static final int MAX_PENDIENTES = 5;
    /** Con menos de estas horas de anticipación ya no se puede cancelar desde la web. */
    static final int HORAS_PARA_CANCELAR = 2;

    private final ReservaRepository reservaRepository;
    private final CanchaRepository canchaRepository;
    private final UserRepository userRepository;
    private final Clock reloj;

    public ReservaService(ReservaRepository reservaRepository, CanchaRepository canchaRepository,
                          UserRepository userRepository, Clock reloj) {
        this.reservaRepository = reservaRepository;
        this.canchaRepository = canchaRepository;
        this.userRepository = userRepository;
        this.reloj = reloj;
    }

    public ReservaDto crear(String email, ReservaRequest req) {
        User user = usuario(email);
        Cancha cancha = canchaRepository.findByIdAndActivaTrue(req.canchaId())
            .orElseThrow(() -> new NotFoundException("No encontramos esa cancha"));
        Sede sede = cancha.getSede();
        int hora = req.hora();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDate hoy = ahora.toLocalDate();

        if (!sede.isActiva() || hora < sede.getHoraApertura() || hora >= sede.getHoraCierre()) {
            throw new IllegalArgumentException("Esa hora está fuera del horario de atención de la sede");
        }
        if (req.fecha().isBefore(hoy)) {
            throw new IllegalArgumentException("Esa fecha ya pasó");
        }
        if (req.fecha().isAfter(hoy.plusDays(DIAS_ADELANTE))) {
            throw new IllegalArgumentException("Solo se puede reservar hasta " + DIAS_ADELANTE + " días adelante");
        }
        if (LocalDateTime.of(req.fecha(), java.time.LocalTime.of(hora, 0)).compareTo(ahora) <= 0) {
            throw new IllegalArgumentException("Ese horario ya empezó. Elige uno más tarde");
        }

        long pendientes = reservaRepository
            .findByUserIdAndEstadoAndFechaGreaterThanEqual(user.getId(), EstadoReserva.CONFIRMADA, hoy).stream()
            .filter(r -> r.inicio().isAfter(ahora)).count();
        if (pendientes >= MAX_PENDIENTES) {
            throw new IllegalArgumentException("Ya tienes " + MAX_PENDIENTES
                + " reservas pendientes. Cancela una o espera a jugarla para reservar otra");
        }

        if (reservaRepository.existsByCanchaIdAndFechaAndHoraAndEstado(cancha.getId(), req.fecha(), hora,
            EstadoReserva.CONFIRMADA)) {
            throw turnoOcupado();
        }

        try {
            Reserva reserva = reservaRepository.saveAndFlush(
                new Reserva(cancha, user, req.fecha(), hora, cancha.precioPara(hora)));
            return dto(reserva, ahora, false);
        } catch (DataIntegrityViolationException e) {
            // Dos personas reservaron el mismo turno a la vez: el índice único de la base
            // dejó pasar a una sola. Se le explica a la otra en vez de mostrarle un 500.
            throw turnoOcupado();
        }
    }

    @Transactional(readOnly = true)
    public List<ReservaDto> mias(String email) {
        User user = usuario(email);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return reservaRepository.delUsuario(user.getId()).stream()
            .map(r -> dto(r, ahora, false)).toList();
    }

    public ReservaDto cancelar(String email, Long id) {
        User user = usuario(email);
        Reserva reserva = reservaRepository.detalle(id)
            .orElseThrow(() -> new NotFoundException("No encontramos esa reserva"));

        // Solo su dueño o un administrador. Se valida aquí y no solo ocultando el botón.
        boolean esDueno = reserva.getUser().getId().equals(user.getId());
        if (!esDueno && user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Esa reserva no es tuya");
        }
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalArgumentException("Esa reserva ya estaba cancelada");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!reserva.inicio().isAfter(ahora)) {
            throw new IllegalArgumentException("No se puede cancelar una reserva que ya empezó");
        }
        // El administrador puede cancelar a último momento (ej.: cancha en mal estado).
        if (esDueno && !cancelable(reserva, ahora)) {
            throw new IllegalArgumentException("Solo puedes cancelar hasta " + HORAS_PARA_CANCELAR
                + " horas antes. Llama a la sede si necesitas cambiarla");
        }

        reserva.cancelar();
        return dto(reserva, ahora, user.getRole() == Role.ADMIN);
    }

    /** Todas las reservas confirmadas de un día, con el nombre de quien reservó. Solo administradores. */
    @Transactional(readOnly = true)
    public List<ReservaDto> agenda(String email, LocalDate fecha) {
        User user = usuario(email);
        if (user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Solo el administrador puede ver la agenda");
        }
        LocalDate dia = fecha != null ? fecha : LocalDate.now(reloj);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return reservaRepository.agendaDelDia(dia).stream()
            .map(r -> dto(r, ahora, true)).toList();
    }

    private ReservaDto dto(Reserva r, LocalDateTime ahora, boolean conCliente) {
        return ReservaDto.from(r, cancelable(r, ahora), !r.inicio().isAfter(ahora), conCliente);
    }

    private boolean cancelable(Reserva r, LocalDateTime ahora) {
        return r.getEstado() == EstadoReserva.CONFIRMADA
            && !ahora.plusHours(HORAS_PARA_CANCELAR).isAfter(r.inicio());
    }

    private User usuario(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }

    private static IllegalArgumentException turnoOcupado() {
        return new IllegalArgumentException("Ese horario ya fue reservado. Elige otro");
    }
}
