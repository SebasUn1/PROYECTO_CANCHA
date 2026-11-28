package com.cancha.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** Un local físico con una o más canchas, en un distrito de Lima. */
@Entity
@Table(name = "sedes")
public class Sede {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String distrito;

    @Column(nullable = false)
    private String direccion;

    private String referencia;

    private String telefono;

    private String descripcion;

    @Column(nullable = false)
    private String servicios = "";

    @Column(name = "hora_apertura", nullable = false)
    private int horaApertura;

    @Column(name = "hora_cierre", nullable = false)
    private int horaCierre;

    @Column(name = "hora_noche", nullable = false)
    private int horaNoche;

    @Column(nullable = false)
    private boolean activa = true;

    @OneToMany(mappedBy = "sede")
    @OrderBy("id")
    private List<Cancha> canchas = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDistrito() {
        return distrito;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getReferencia() {
        return referencia;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public List<String> getServicios() {
        if (servicios == null || servicios.isBlank()) {
            return List.of();
        }
        return Arrays.stream(servicios.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public int getHoraApertura() {
        return horaApertura;
    }

    public int getHoraCierre() {
        return horaCierre;
    }

    public int getHoraNoche() {
        return horaNoche;
    }

    public boolean isActiva() {
        return activa;
    }

    /** Solo las canchas habilitadas: una cancha en mantenimiento no se ofrece. */
    public List<Cancha> getCanchasActivas() {
        return canchas.stream().filter(Cancha::isActiva).toList();
    }
}
