package com.cancha.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.cancha.config.NotFoundException;
import com.cancha.dto.AdminReservaRequest;
import com.cancha.dto.BloqueoRequest;
import com.cancha.dto.ReservaDto;
import com.cancha.dto.ReservaRequest;
import com.cancha.model.Cancha;
import com.cancha.model.EstadoReserva;
import com.cancha.model.Reserva;
import com.cancha.model.Sede;
import com.cancha.model.TipoReserva;
import com.cancha.repository.CanchaRepository;
import com.cancha.repository.ReservaRepository;

/**
 * Las reglas de las reservas. El cliente reserva sin cuenta y se identifica con el código
 * de su reserva; el administrador (rutas /api/admin, protegidas en SecurityConfig) ve la
 * agenda, anota reservas a mano, bloquea horas y cancela. El frontend solo refleja estas
 * reglas, nunca las decide.
 */
@Service
@Transactional
public class ReservaService {

    /** Cuántos días hacia adelante puede reservar un cliente. */
    static final int DIAS_ADELANTE = 30;
    /** Cuántas reservas pendientes puede tener un mismo correo (sin pago, evita acaparar). */
    static final int MAX_PENDIENTES = 5;
    /** Con menos de estas horas de anticipación el cliente ya no cancela desde la web: llama a la sede. */
    static final int HORAS_PARA_CANCELAR = 2;
    /** El historial se pide por rangos: evita traer años de reservas de un golpe. */
    static final int MAX_DIAS_HISTORIAL = 92;
    private static final int MAX_FILAS_HISTORIAL = 500;

    /** Sin 0/O, 1/I/L: el código se dicta por teléfono y se lee en el correo. */
    private static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    /** 32^8 combinaciones: el código da acceso a la reserva, así que no puede ser adivinable. */
    private static final int LARGO_CODIGO = 8;
    private static final SecureRandom AZAR = new SecureRandom();

    private final ReservaRepository reservaRepository;
    private final CanchaRepository canchaRepository;
    private final EmailService emailService;
    private final Clock reloj;

    public ReservaService(ReservaRepository reservaRepository, CanchaRepository canchaRepository,
                          EmailService emailService, Clock reloj) {
        this.reservaRepository = reservaRepository;
        this.canchaRepository = canchaRepository;
        this.emailService = emailService;
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------ cliente

    public ReservaDto crear(ReservaRequest req) {
        Cancha cancha = cancha(req.canchaId());
        Sede sede = cancha.getSede();
        int hora = req.hora();
        int duracion = req.duracion() == null ? 1 : req.duracion();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDate hoy = ahora.toLocalDate();

        if (req.fecha().isBefore(hoy)) {
            throw new IllegalArgumentException("Esa fecha ya pasó");
        }
        if (req.fecha().isAfter(hoy.plusDays(DIAS_ADELANTE))) {
            throw new IllegalArgumentException("Solo se puede reservar hasta " + DIAS_ADELANTE + " días adelante");
        }
        if (LocalDateTime.of(req.fecha(), LocalTime.of(hora, 0)).compareTo(ahora) <= 0) {
            throw new IllegalArgumentException("Ese horario ya empezó. Elige uno más tarde");
        }

        String nombre = req.nombre().trim();
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        String telefono = req.telefono().trim();

        // Sin cuenta no hay a quién contarle las reservas: se cuentan por correo.
        long pendientes = reservaRepository
            .findByEmailContactoAndEstadoAndFechaGreaterThanEqual(email, EstadoReserva.CONFIRMADA, hoy).stream()
            .filter(r -> r.getTipo() == TipoReserva.CLIENTE && r.inicio().isAfter(ahora))
            .map(Reserva::getGrupo).distinct().count();
        if (pendientes >= MAX_PENDIENTES) {
            throw new IllegalArgumentException("Ya tienes " + MAX_PENDIENTES
                + " reservas pendientes con ese correo. Cancela una o espera a jugarla para reservar otra");
        }

        List<Reserva> filas = apartar(cancha, req.fecha(), hora, duracion, TipoReserva.CLIENTE, nombre, email,
            telefono, vacioANull(req.notas()), "Ese horario ya fue reservado. Elige otro");
        ReservaDto dto = dto(filas, ahora, false);

        // Se avisa por correo solo cuando la reserva ya quedó guardada de verdad.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                emailService.enviarConfirmacion(dto, nombre, email);
            }
        });
        return dto;
    }

    /** La reserva de un cliente, por su código. Sin datos de contacto. */
    @Transactional(readOnly = true)
    public ReservaDto ver(String codigo) {
        List<Reserva> filas = delCliente(codigo);
        return dto(filas, LocalDateTime.now(reloj), false);
    }

    public ReservaDto cancelarPorCodigo(String codigo) {
        List<Reserva> filas = delCliente(codigo);
        Reserva primera = filas.get(0);
        if (primera.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalArgumentException("Esa reserva ya estaba cancelada");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!primera.inicio().isAfter(ahora)) {
            throw new IllegalArgumentException("No se puede cancelar una reserva que ya empezó");
        }
        if (!cancelable(primera, ahora)) {
            String telefono = primera.getCancha().getSede().getTelefono();
            throw new IllegalArgumentException("Faltan menos de " + HORAS_PARA_CANCELAR
                + " horas: ya no se puede cancelar desde la web. Llama al administrador"
                + (telefono == null ? "" : " al " + telefono) + " para cambiarla");
        }
        filas.forEach(Reserva::cancelar);
        return dto(filas, ahora, false);
    }

    // ------------------------------------------------------------ administrador

    /** Todo lo confirmado de un día (reservas, anotadas a mano y bloqueos), con datos de contacto. */
    @Transactional(readOnly = true)
    public List<ReservaDto> agenda(LocalDate fecha) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now(reloj);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return agrupar(reservaRepository.agendaDelDia(dia)).stream().map(f -> dto(f, ahora, true)).toList();
    }

    /**
     * Reservas de un rango de fechas, canceladas incluidas, de la más nueva a la más vieja.
     * Los filtros opcionales se aplican aquí y no en la consulta: con un rango acotado son
     * pocas filas, y se evita el problema de parámetros nulos tipados de PostgreSQL.
     *
     * @param q texto libre: código, nombre o teléfono
     */
    @Transactional(readOnly = true)
    public List<ReservaDto> historial(LocalDate desde, LocalDate hasta, String sedeSlug, String estado, String q) {
        if (desde == null || hasta == null || hasta.isBefore(desde)) {
            throw new IllegalArgumentException("Indica un rango de fechas válido (desde y hasta)");
        }
        if (ChronoUnit.DAYS.between(desde, hasta) > MAX_DIAS_HISTORIAL) {
            throw new IllegalArgumentException("El rango puede abarcar como máximo " + MAX_DIAS_HISTORIAL + " días");
        }
        String texto = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return agrupar(reservaRepository.entre(desde, hasta)).stream()
            .filter(f -> sedeSlug == null || sedeSlug.isBlank() || f.get(0).getCancha().getSede().getSlug().equals(sedeSlug))
            .filter(f -> estado == null || estado.isBlank() || f.get(0).getEstado().name().equalsIgnoreCase(estado))
            .filter(f -> texto.isEmpty() || coincide(f.get(0), texto))
            .limit(MAX_FILAS_HISTORIAL)
            .map(f -> dto(f, ahora, true)).toList();
    }

    /** Anota una reserva a mano. No aplica el tope de 30 días ni el de pendientes: es el administrador. */
    public ReservaDto crearManual(AdminReservaRequest req) {
        Cancha cancha = cancha(req.canchaId());
        LocalDateTime ahora = LocalDateTime.now(reloj);
        validarFechaAdmin(req.fecha(), ahora);
        int duracion = req.duracion() == null ? 1 : req.duracion();
        List<Reserva> filas = apartar(cancha, req.fecha(), req.hora(), duracion, TipoReserva.MANUAL,
            req.nombre().trim(), vacioANull(req.email()) == null ? null : req.email().trim().toLowerCase(Locale.ROOT),
            vacioANull(req.telefono()), vacioANull(req.notas()), OCUPADO_ADMIN);
        return dto(filas, ahora, true);
    }

    /** Bloquea horas de una cancha. Cuestan 0 y no cuentan en lo "por cobrar". */
    public ReservaDto bloquear(BloqueoRequest req) {
        Cancha cancha = cancha(req.canchaId());
        LocalDateTime ahora = LocalDateTime.now(reloj);
        validarFechaAdmin(req.fecha(), ahora);
        int duracion = req.duracion() == null ? 1 : req.duracion();
        List<Reserva> filas = apartar(cancha, req.fecha(), req.hora(), duracion, TipoReserva.BLOQUEO, "Bloqueo",
            null, null, req.motivo().trim(), OCUPADO_ADMIN);
        return dto(filas, ahora, true);
    }

    /** Cancela una reserva, o quita un bloqueo, completo (todas sus horas). Siempre que no haya empezado. */
    public ReservaDto cancelarComoAdmin(Long id) {
        Reserva reserva = reservaRepository.detalle(id)
            .orElseThrow(() -> new NotFoundException("No encontramos esa reserva"));
        List<Reserva> filas = reservaRepository.delGrupo(reserva.getGrupo());
        Reserva primera = filas.get(0);
        if (primera.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalArgumentException("Esa reserva ya estaba cancelada");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!primera.inicio().isAfter(ahora)) {
            throw new IllegalArgumentException("No se puede cancelar una reserva que ya empezó");
        }
        filas.forEach(Reserva::cancelar);
        return dto(filas, ahora, true);
    }

    // ------------------------------------------------------------------ interno

    private static final String OCUPADO_ADMIN =
        "Ese horario ya está ocupado (reserva o bloqueo). Cancélalo primero";

    /**
     * Guarda las horas seguidas de una reserva, todas o ninguna. Aquí se valida lo común a
     * los tres tipos: el horario de la sede y que ninguna hora esté tomada.
     */
    private List<Reserva> apartar(Cancha cancha, LocalDate fecha, int hora, int duracion, TipoReserva tipo,
                                  String nombre, String email, String telefono, String notas, String mensajeOcupado) {
        Sede sede = cancha.getSede();
        if (!sede.isActiva() || hora < sede.getHoraApertura() || hora >= sede.getHoraCierre()) {
            throw new IllegalArgumentException("Esa hora está fuera del horario de atención de la sede");
        }
        if (hora + duracion > sede.getHoraCierre()) {
            throw new IllegalArgumentException("Esa reserva terminaría después del cierre de la sede. Elige menos horas");
        }
        // Todas las horas tienen que estar libres: si una sola está tomada, no se aparta ninguna.
        for (int h = hora; h < hora + duracion; h++) {
            if (reservaRepository.existsByCanchaIdAndFechaAndHoraAndEstado(cancha.getId(), fecha, h,
                EstadoReserva.CONFIRMADA)) {
                throw new IllegalArgumentException(mensajeOcupado);
            }
        }

        UUID grupo = UUID.randomUUID();
        String codigo = codigoNuevo();
        List<Reserva> nuevas = new ArrayList<>();
        for (int h = hora; h < hora + duracion; h++) {
            BigDecimal precio = tipo == TipoReserva.BLOQUEO ? BigDecimal.ZERO : cancha.precioPara(h);
            nuevas.add(new Reserva(cancha, fecha, h, precio, grupo, codigo, tipo, nombre, email, telefono, notas));
        }
        try {
            reservaRepository.saveAllAndFlush(nuevas);
        } catch (DataIntegrityViolationException e) {
            // Dos personas reservaron el mismo turno a la vez: el índice único de la base
            // dejó pasar a una sola. Se le explica a la otra en vez de mostrarle un 500.
            throw new IllegalArgumentException(mensajeOcupado);
        }
        return nuevas;
    }

    /** El administrador puede anotar para hoy aunque la hora ya haya empezado (alguien llegó al local), pero no para el pasado. */
    private static void validarFechaAdmin(LocalDate fecha, LocalDateTime ahora) {
        if (fecha.isBefore(ahora.toLocalDate())) {
            throw new IllegalArgumentException("Esa fecha ya pasó");
        }
    }

    private Cancha cancha(Long id) {
        return canchaRepository.findByIdAndActivaTrue(id)
            .orElseThrow(() -> new NotFoundException("No encontramos esa cancha"));
    }

    /** Las horas de una reserva de cliente (o anotada a mano) por su código. Un bloqueo no se consulta por código. */
    private List<Reserva> delCliente(String codigo) {
        List<Reserva> filas = reservaRepository.delCodigo(codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT));
        if (filas.isEmpty() || filas.get(0).getTipo() == TipoReserva.BLOQUEO) {
            throw new NotFoundException("No encontramos una reserva con ese código");
        }
        return filas;
    }

    private String codigoNuevo() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder("RES-");
            for (int i = 0; i < LARGO_CODIGO; i++) {
                sb.append(ALFABETO.charAt(AZAR.nextInt(ALFABETO.length())));
            }
            codigo = sb.toString();
        } while (reservaRepository.existsByCodigo(codigo));
        return codigo;
    }

    private static boolean coincide(Reserva r, String texto) {
        return r.getCodigo().toLowerCase(Locale.ROOT).contains(texto)
            || r.getNombreContacto().toLowerCase(Locale.ROOT).contains(texto)
            || (r.getTelefonoContacto() != null && r.getTelefonoContacto().contains(texto));
    }

    private static String vacioANull(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    /** Junta las filas (una por hora) en reservas, cada una con sus horas en orden. */
    private static List<List<Reserva>> agrupar(List<Reserva> filas) {
        Map<UUID, List<Reserva>> porGrupo = new LinkedHashMap<>();
        filas.forEach(r -> porGrupo.computeIfAbsent(r.getGrupo(), g -> new ArrayList<>()).add(r));
        porGrupo.values().forEach(l -> l.sort(Comparator.comparingInt(Reserva::getHora)));
        return new ArrayList<>(porGrupo.values());
    }

    private ReservaDto dto(List<Reserva> filas, LocalDateTime ahora, boolean conCliente) {
        Reserva primera = filas.get(0);
        return ReservaDto.from(filas, cancelable(primera, ahora), !primera.inicio().isAfter(ahora), conCliente);
    }

    private boolean cancelable(Reserva r, LocalDateTime ahora) {
        return r.getEstado() == EstadoReserva.CONFIRMADA
            && !ahora.plusHours(HORAS_PARA_CANCELAR).isAfter(r.inicio());
    }
}
