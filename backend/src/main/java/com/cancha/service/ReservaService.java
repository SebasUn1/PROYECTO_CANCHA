package com.cancha.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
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

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.cancha.config.NotFoundException;
import com.cancha.dto.AdminReservaRequest;
import com.cancha.dto.BloqueoRequest;
import com.cancha.dto.EditarReservaRequest;
import com.cancha.dto.ReservaDto;
import com.cancha.dto.ReservaRequest;
import com.cancha.model.Cancha;
import com.cancha.model.Deporte;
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
    /** Cuántas reservas por jugar (por pagar o ya pagadas) puede tener un mismo correo: evita acaparar horarios. */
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

    /** Estados que ocupan el horario: lo que espera pago y lo ya pagado. */
    private static final List<EstadoReserva> OCUPAN = List.of(EstadoReserva.PENDIENTE, EstadoReserva.CONFIRMADA);

    private final ReservaRepository reservaRepository;
    private final CanchaRepository canchaRepository;
    private final EmailService emailService;
    private final Clock reloj;
    private final int minutosPago;

    public ReservaService(ReservaRepository reservaRepository, CanchaRepository canchaRepository,
                          EmailService emailService, Clock reloj,
                          @Value("${app.reserva.minutos-pago:120}") int minutosPago) {
        this.reservaRepository = reservaRepository;
        this.canchaRepository = canchaRepository;
        this.emailService = emailService;
        this.reloj = reloj;
        this.minutosPago = minutosPago;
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

        // Lo vencido se libera antes de contar, para que no le estorbe a quien ya no tiene nada pendiente.
        expirarVencidas();
        // Sin cuenta no hay a quién contarle las reservas: se cuentan por correo.
        long pendientes = reservaRepository
            .findByEmailContactoAndEstadoInAndFechaGreaterThanEqual(email, OCUPAN, hoy).stream()
            .filter(r -> r.getTipo() == TipoReserva.CLIENTE && r.inicio().isAfter(ahora))
            .map(Reserva::getGrupo).distinct().count();
        if (pendientes >= MAX_PENDIENTES) {
            throw new IllegalArgumentException("Ya tienes " + MAX_PENDIENTES
                + " reservas por jugar con ese correo. Cancela una o espera a jugarla para reservar otra");
        }

        List<Reserva> filas = apartar(cancha, req.fecha(), hora, duracion, TipoReserva.CLIENTE, nombre, email,
            telefono, vacioANull(req.notas()), Deporte.desde(req.deporte()), null, "Ese horario ya fue reservado. Elige otro");
        ReservaDto dto = dto(filas, false);
        avisarPorCorreo(dto, nombre, email);
        return dto;
    }

    /** Un cliente avisa que pagó cuando el administrador lo confirma: aquí se cierra el ciclo del pago. */
    public ReservaDto confirmarComoAdmin(Long id) {
        Reserva reserva = reservaRepository.detalle(id)
            .orElseThrow(() -> new NotFoundException("No encontramos esa reserva"));
        List<Reserva> filas = reservaRepository.delGrupo(reserva.getGrupo());
        Reserva primera = filas.get(0);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        EstadoReserva estado = primera.estadoA(Instant.now(reloj));
        if (estado == EstadoReserva.CONFIRMADA) {
            throw new IllegalArgumentException("Esa reserva ya estaba confirmada");
        }
        if (estado == EstadoReserva.CANCELADA) {
            throw new IllegalArgumentException("Esa reserva fue cancelada: no se puede confirmar");
        }
        if (!primera.inicio().isAfter(ahora)) {
            throw new IllegalArgumentException("No se puede confirmar una reserva que ya empezó");
        }
        // Si el plazo venció pero el horario sigue libre, se acepta: el cliente pudo pagar a tiempo y
        // el comprobante llegar tarde. Si otra persona ya lo tomó, el índice único lo impide.
        filas.forEach(Reserva::confirmar);
        try {
            reservaRepository.saveAllAndFlush(filas);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("Ese horario ya lo tomó otra persona: no se puede confirmar");
        }
        ReservaDto dto = dto(filas, true);
        if (primera.getEmailContacto() != null) {
            avisarPorCorreo(dto, primera.getNombreContacto(), primera.getEmailContacto());
        }
        return dto;
    }

    /**
     * Corrige una reserva confirmada (aunque ya se haya jugado): cuántas horas duró y/o cuánto se cobró.
     * Alargarla pide que las horas siguientes estén libres; acortarla quita las últimas horas.
     */
    public ReservaDto editarComoAdmin(Long id, EditarReservaRequest req) {
        if (req.duracion() == null && req.precio() == null) {
            throw new IllegalArgumentException("Indica la nueva duración o el nuevo precio");
        }
        Reserva reserva = reservaRepository.detalle(id)
            .orElseThrow(() -> new NotFoundException("No encontramos esa reserva"));
        List<Reserva> filas = new ArrayList<>(reservaRepository.delGrupo(reserva.getGrupo()));
        Reserva primera = filas.get(0);
        if (primera.getTipo() == TipoReserva.BLOQUEO) {
            throw new IllegalArgumentException("Un bloqueo no se edita: quítalo y vuelve a bloquear");
        }
        if (primera.estadoA(Instant.now(reloj)) != EstadoReserva.CONFIRMADA) {
            throw new IllegalArgumentException("Solo se puede editar una reserva confirmada. Si aún espera pago, confírmala primero");
        }

        Sede sede = primera.getCancha().getSede();
        if (req.duracion() != null && req.duracion() != filas.size()) {
            int nueva = req.duracion();
            if (nueva > filas.size()) {
                if (primera.getHora() + nueva > sede.getHoraCierre()) {
                    throw new IllegalArgumentException("Esa reserva terminaría después del cierre de la sede. Elige menos horas");
                }
                Reserva ultima = filas.get(filas.size() - 1);
                for (int h = ultima.getHora() + 1; h < primera.getHora() + nueva; h++) {
                    if (reservaRepository.existsByCanchaIdAndFechaAndHoraAndEstadoIn(primera.getCancha().getId(),
                        primera.getFecha(), h, OCUPAN)) {
                        throw new IllegalArgumentException("No se puede alargar: la hora de las " + h + ":00 ya está ocupada");
                    }
                    Reserva fila = new Reserva(primera.getCancha(), primera.getFecha(), h, primera.getCancha().precioPara(h),
                        primera.getGrupo(), primera.getCodigo(), primera.getTipo(), primera.getNombreContacto(),
                        primera.getEmailContacto(), primera.getTelefonoContacto(), primera.getNotas(), primera.getDeporte());
                    fila.confirmar();
                    filas.add(fila);
                }
            } else {
                List<Reserva> sobrantes = new ArrayList<>(filas.subList(nueva, filas.size()));
                reservaRepository.deleteAll(sobrantes);
                filas.removeAll(sobrantes);
            }
        }
        if (req.precio() != null) {
            List<BigDecimal> partes = repartir(req.precio(), filas.size());
            for (int i = 0; i < filas.size(); i++) {
                filas.get(i).cambiarPrecio(partes.get(i));
            }
        }
        try {
            reservaRepository.saveAllAndFlush(filas);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("No se puede alargar: otra persona tomó ese horario");
        }
        return dto(filas, true);
    }

    /** Reparte un total entre las horas: centavos exactos, y lo que sobra del redondeo va a la primera hora. */
    private static List<BigDecimal> repartir(BigDecimal total, int horas) {
        BigDecimal exacto = total.setScale(2, RoundingMode.HALF_UP);
        BigDecimal parte = exacto.divide(BigDecimal.valueOf(horas), 2, RoundingMode.DOWN);
        BigDecimal resto = exacto.subtract(parte.multiply(BigDecimal.valueOf(horas)));
        List<BigDecimal> partes = new ArrayList<>();
        for (int i = 0; i < horas; i++) {
            partes.add(i == 0 ? parte.add(resto) : parte);
        }
        return partes;
    }

    /**
     * Libera los horarios de reservas cuyo plazo de pago venció. Lo llama una tarea cada
     * minuto y, además, cada vez que se aparta un horario, para no esperar a la tarea.
     */
    public int expirarVencidas() {
        return reservaRepository.expirarVencidas(Instant.now(reloj));
    }

    /** Se avisa por correo solo cuando la reserva ya quedó guardada de verdad. */
    private void avisarPorCorreo(ReservaDto dto, String nombre, String email) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                emailService.enviarConfirmacion(dto, nombre, email);
            }
        });
    }

    /** La reserva de un cliente, por su código. Sin datos de contacto. */
    @Transactional(readOnly = true)
    public ReservaDto ver(String codigo) {
        List<Reserva> filas = delCliente(codigo);
        return dto(filas, false);
    }

    public ReservaDto cancelarPorCodigo(String codigo) {
        List<Reserva> filas = delCliente(codigo);
        Reserva primera = filas.get(0);
        verificarCancelable(primera);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!primera.inicio().isAfter(ahora)) {
            throw new IllegalArgumentException("No se puede cancelar una reserva que ya empezó");
        }
        if (!cancelable(primera, primera.estadoA(Instant.now(reloj)), ahora)) {
            String telefono = primera.getCancha().getSede().getTelefono();
            throw new IllegalArgumentException("Faltan menos de " + HORAS_PARA_CANCELAR
                + " horas: ya no se puede cancelar desde la web. Llama al administrador"
                + (telefono == null ? "" : " al " + telefono) + " para cambiarla");
        }
        filas.forEach(Reserva::cancelar);
        return dto(filas, false);
    }

    /** Una reserva ya cancelada o vencida no se vuelve a cancelar: se explica por qué. */
    private void verificarCancelable(Reserva primera) {
        EstadoReserva estado = primera.estadoA(Instant.now(reloj));
        if (estado == EstadoReserva.CANCELADA) {
            throw new IllegalArgumentException("Esa reserva ya estaba cancelada");
        }
        if (estado == EstadoReserva.EXPIRADA) {
            throw new IllegalArgumentException("Esa reserva venció por falta de pago y el horario ya se liberó");
        }
    }

    // ------------------------------------------------------------ administrador

    /**
     * Todo lo vigente de un día (confirmado, por pagar, anotado a mano y bloqueos), con datos de
     * contacto. Lo vencido o cancelado no aparece: el historial lo guarda.
     */
    @Transactional(readOnly = true)
    public List<ReservaDto> agenda(LocalDate fecha) {
        LocalDate dia = fecha != null ? fecha : LocalDate.now(reloj);
        Instant ahora = Instant.now(reloj);
        return agrupar(reservaRepository.agendaDelDia(dia)).stream()
            .filter(f -> f.get(0).estadoA(ahora) != EstadoReserva.EXPIRADA)
            .map(f -> dto(f, true)).toList();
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
        String texto = q == null ? "" : sinTildes(q.trim());
        Instant ahora = Instant.now(reloj);
        return agrupar(reservaRepository.entre(desde, hasta)).stream()
            .filter(f -> sedeSlug == null || sedeSlug.isBlank() || f.get(0).getCancha().getSede().getSlug().equals(sedeSlug))
            .filter(f -> estado == null || estado.isBlank() || f.get(0).estadoA(ahora).name().equalsIgnoreCase(estado))
            .filter(f -> texto.isEmpty() || coincide(f.get(0), texto))
            .limit(MAX_FILAS_HISTORIAL)
            .map(f -> dto(f, true)).toList();
    }

    /** Anota una reserva a mano. No aplica el tope de 30 días ni el de pendientes: es el administrador. */
    public ReservaDto crearManual(AdminReservaRequest req) {
        Cancha cancha = cancha(req.canchaId());
        LocalDateTime ahora = LocalDateTime.now(reloj);
        validarFechaAdmin(req.fecha(), ahora);
        int duracion = req.duracion() == null ? 1 : req.duracion();
        Deporte deporte = Deporte.desde(req.deporte());
        // La tarifa de la cancha no dice cuánto vale un evento: el administrador lo acuerda y lo escribe.
        if (deporte == Deporte.EVENTO && req.precio() == null) {
            throw new IllegalArgumentException("Indica el precio del evento");
        }
        List<Reserva> filas = apartar(cancha, req.fecha(), req.hora(), duracion, TipoReserva.MANUAL,
            req.nombre().trim(), vacioANull(req.email()) == null ? null : req.email().trim().toLowerCase(Locale.ROOT),
            vacioANull(req.telefono()), vacioANull(req.notas()), deporte, req.precio(), OCUPADO_ADMIN);
        return dto(filas, true);
    }

    /** Bloquea horas de una cancha. Cuestan 0 y no cuentan en lo "por cobrar". */
    public ReservaDto bloquear(BloqueoRequest req) {
        Cancha cancha = cancha(req.canchaId());
        LocalDateTime ahora = LocalDateTime.now(reloj);
        validarFechaAdmin(req.fecha(), ahora);
        int duracion = req.duracion() == null ? 1 : req.duracion();
        List<Reserva> filas = apartar(cancha, req.fecha(), req.hora(), duracion, TipoReserva.BLOQUEO, "Bloqueo",
            null, null, req.motivo().trim(), Deporte.FUTBOL, null, OCUPADO_ADMIN);
        return dto(filas, true);
    }

    /** Cancela una reserva, o quita un bloqueo, completo (todas sus horas). Siempre que no haya empezado. */
    public ReservaDto cancelarComoAdmin(Long id) {
        Reserva reserva = reservaRepository.detalle(id)
            .orElseThrow(() -> new NotFoundException("No encontramos esa reserva"));
        List<Reserva> filas = reservaRepository.delGrupo(reserva.getGrupo());
        Reserva primera = filas.get(0);
        verificarCancelable(primera);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!primera.inicio().isAfter(ahora)) {
            throw new IllegalArgumentException("No se puede cancelar una reserva que ya empezó");
        }
        filas.forEach(Reserva::cancelar);
        return dto(filas, true);
    }

    // ------------------------------------------------------------------ interno

    private static final String OCUPADO_ADMIN =
        "Ese horario ya está ocupado (reserva o bloqueo). Cancélalo primero";

    /**
     * Guarda las horas seguidas de una reserva, todas o ninguna. Aquí se valida lo común a
     * los tres tipos: el horario de la sede y que ninguna hora esté tomada.
     */
    private List<Reserva> apartar(Cancha cancha, LocalDate fecha, int hora, int duracion, TipoReserva tipo,
                                  String nombre, String email, String telefono, String notas, Deporte deporte,
                                  BigDecimal precioTotal, String mensajeOcupado) {
        Sede sede = cancha.getSede();
        // Un horario con el plazo de pago vencido está libre aunque la tarea aún no lo haya marcado.
        expirarVencidas();
        if (!sede.isActiva() || hora < sede.getHoraApertura() || hora >= sede.getHoraCierre()) {
            throw new IllegalArgumentException("Esa hora está fuera del horario de atención de la sede");
        }
        if (hora + duracion > sede.getHoraCierre()) {
            throw new IllegalArgumentException("Esa reserva terminaría después del cierre de la sede. Elige menos horas");
        }
        // Todas las horas tienen que estar libres: si una sola está tomada, no se aparta ninguna.
        for (int h = hora; h < hora + duracion; h++) {
            if (reservaRepository.existsByCanchaIdAndFechaAndHoraAndEstadoIn(cancha.getId(), fecha, h, OCUPAN)) {
                throw new IllegalArgumentException(mensajeOcupado);
            }
        }

        UUID grupo = UUID.randomUUID();
        String codigo = codigoNuevo();
        // Solo lo que reserva un cliente espera pago. Lo que anota el administrador (alguien que
        // ya habló con él o llegó al local) y los bloqueos nacen confirmados.
        Instant venceEn = tipo == TipoReserva.CLIENTE ? Instant.now(reloj).plus(minutosPago, ChronoUnit.MINUTES) : null;
        List<Reserva> nuevas = new ArrayList<>();
        // Con precio acordado (descuento, evento) se reparte entre las horas; si no, rige la tarifa de la cancha.
        List<BigDecimal> acordado = precioTotal == null ? null : repartir(precioTotal, duracion);
        for (int h = hora; h < hora + duracion; h++) {
            BigDecimal precio = tipo == TipoReserva.BLOQUEO ? BigDecimal.ZERO
                : acordado != null ? acordado.get(h - hora) : cancha.precioPara(h);
            Reserva fila = new Reserva(cancha, fecha, h, precio, grupo, codigo, tipo, nombre, email, telefono, notas,
                deporte);
            if (venceEn != null) {
                fila.esperarPago(venceEn);
            }
            nuevas.add(fila);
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

    /** Sin tildes ni mayúsculas: quien busca "perez" quiere encontrar a "Pérez". */
    private static String sinTildes(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static boolean coincide(Reserva r, String texto) {
        return r.getCodigo().toLowerCase(Locale.ROOT).contains(texto)
            || sinTildes(r.getNombreContacto()).contains(texto)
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

    private ReservaDto dto(List<Reserva> filas, boolean conCliente) {
        Reserva primera = filas.get(0);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        EstadoReserva estado = primera.estadoA(Instant.now(reloj));
        return ReservaDto.from(filas, estado, cancelable(primera, estado, ahora), !primera.inicio().isAfter(ahora),
            conCliente);
    }

    /**
     * Sin pago hecho no hay nada que devolver: una reserva por pagar se cancela hasta que empieza.
     * Una ya pagada exige {@value #HORAS_PARA_CANCELAR} horas de anticipación; después se
     * acuerda la devolución por teléfono.
     */
    private boolean cancelable(Reserva r, EstadoReserva estado, LocalDateTime ahora) {
        if (estado == EstadoReserva.PENDIENTE) {
            return r.inicio().isAfter(ahora);
        }
        return estado == EstadoReserva.CONFIRMADA && !ahora.plusHours(HORAS_PARA_CANCELAR).isAfter(r.inicio());
    }
}
