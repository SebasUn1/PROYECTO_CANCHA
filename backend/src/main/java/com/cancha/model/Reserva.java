package com.cancha.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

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

/** Un turno de una hora, en una cancha, para una persona. */
@Entity
@Table(name = "reservas")
public class Reserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cancha_id", nullable = false)
    private Cancha cancha;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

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

    protected Reserva() {
    }

    public Reserva(Cancha cancha, User user, LocalDate fecha, int hora, BigDecimal precio) {
        this.cancha = cancha;
        this.user = user;
        this.fecha = fecha;
        this.hora = hora;
        this.precio = precio;
    }

    public Long getId() {
        return id;
    }

    public Cancha getCancha() {
        return cancha;
    }

    public User getUser() {
        return user;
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

    public void cancelar() {
        this.estado = EstadoReserva.CANCELADA;
    }

    /** Cuándo empieza el turno, en la hora local del negocio. */
    public LocalDateTime inicio() {
        return LocalDateTime.of(fecha, LocalTime.of(hora, 0));
    }
}
