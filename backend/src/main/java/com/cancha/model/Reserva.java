package com.cancha.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Un turno de una hora, en una cancha. Una reserva de varias horas seguidas son varias
 * filas con el mismo {@code grupo} y {@code codigo}: así el índice único de la base sigue
 * protegiendo cada hora por separado. El {@code codigo} es lo que el cliente usa para ver
 * o cancelar su reserva, ya que no tiene cuenta.
 */
@Entity
@Table(name = "reservas")
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cancha_id", nullable = false)
    private Cancha cancha;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private int hora;

    @Column(nullable = false)
    private BigDecimal precio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoReserva estado = EstadoReserva.CONFIRMADA;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private UUID grupo;

    @Column(nullable = false)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoReserva tipo;

    @Column(name = "nombre_contacto", nullable = false)
    private String nombreContacto;

    @Column(name = "email_contacto")
    private String emailContacto;

    @Column(name = "telefono_contacto")
    private String telefonoContacto;

    @Column
    private String notas;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Deporte deporte = Deporte.FUTBOL;

    /** Hasta cuándo se espera el pago. Solo tiene valor mientras la reserva está PENDIENTE. */
    @Column(name = "vence_en")
    private Instant venceEn;

    protected Reserva() {
    }

    public Reserva(Cancha cancha, LocalDate fecha, int hora, BigDecimal precio, UUID grupo, String codigo,
                   TipoReserva tipo, String nombreContacto, String emailContacto, String telefonoContacto,
                   String notas, Deporte deporte) {
        this.cancha = cancha;
        this.fecha = fecha;
        this.hora = hora;
        this.precio = precio;
        this.grupo = grupo;
        this.codigo = codigo;
        this.tipo = tipo;
        this.nombreContacto = nombreContacto;
        this.emailContacto = emailContacto;
        this.telefonoContacto = telefonoContacto;
        this.notas = notas;
        this.deporte = deporte;
    }

    /** Cambia lo cobrado por esta hora (descuento, ajuste o evento con precio acordado). */
    public void cambiarPrecio(BigDecimal nuevo) {
        this.precio = nuevo;
    }

    public Long getId() {
        return id;
    }

    public Cancha getCancha() {
        return cancha;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public int getHora() {
        return hora;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public EstadoReserva getEstado() {
        return estado;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public UUID getGrupo() {
        return grupo;
    }

    public String getCodigo() {
        return codigo;
    }

    public TipoReserva getTipo() {
        return tipo;
    }

    public String getNombreContacto() {
        return nombreContacto;
    }

    public String getEmailContacto() {
        return emailContacto;
    }

    public String getTelefonoContacto() {
        return telefonoContacto;
    }

    public Deporte getDeporte() {
        return deporte;
    }

    public String getNotas() {
        return notas;
    }

    public Instant getVenceEn() {
        return venceEn;
    }

    /** Aparta el horario a la espera del pago, hasta {@code venceEn}. */
    public void esperarPago(Instant venceEn) {
        this.estado = EstadoReserva.PENDIENTE;
        this.venceEn = venceEn;
    }

    public void confirmar() {
        this.estado = EstadoReserva.CONFIRMADA;
        this.venceEn = null;
    }

    public void cancelar() {
        this.estado = EstadoReserva.CANCELADA;
        this.venceEn = null;
    }

    /**
     * El estado real en este instante. Una reserva PENDIENTE cuyo plazo ya pasó se ve como
     * EXPIRADA aunque la tarea que la marca en la base todavía no haya corrido: así nadie ve
     * como "por pagar" algo que ya no cuenta.
     */
    public EstadoReserva estadoA(Instant ahora) {
        if (estado == EstadoReserva.PENDIENTE && venceEn != null && !venceEn.isAfter(ahora)) {
            return EstadoReserva.EXPIRADA;
        }
        return estado;
    }

    /** Cuándo empieza el turno, en la hora local del negocio. */
    public LocalDateTime inicio() {
        return LocalDateTime.of(fecha, LocalTime.of(hora, 0));
    }
}
