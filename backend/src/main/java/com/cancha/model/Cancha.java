package com.cancha.model;

import java.math.BigDecimal;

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

/** Una cancha concreta dentro de una sede. Es lo que se reserva, por hora. */
@Entity
@Table(name = "canchas")
public class Cancha {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false)
    private Sede sede;

    @Column(nullable = false)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCancha tipo;

    @Column(nullable = false)
    private boolean techada;

    @Column(name = "precio_dia", nullable = false)
    private BigDecimal precioDia;

    @Column(name = "precio_noche", nullable = false)
    private BigDecimal precioNoche;

    @Column(nullable = false)
    private boolean activa = true;

    public Long getId() {
        return id;
    }

    public Sede getSede() {
        return sede;
    }

    public String getNombre() {
        return nombre;
    }

    public TipoCancha getTipo() {
        return tipo;
    }

    public boolean isTechada() {
        return techada;
    }

    public BigDecimal getPrecioDia() {
        return precioDia;
    }

    public BigDecimal getPrecioNoche() {
        return precioNoche;
    }

    public boolean isActiva() {
        return activa;
    }

    /** El precio de un turno depende de si empieza antes o desde la hora de noche de la sede. */
    public BigDecimal precioPara(int hora) {
        return hora >= sede.getHoraNoche() ? precioNoche : precioDia;
    }
}
