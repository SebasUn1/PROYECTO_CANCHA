package com.cancha.dto;

import java.math.BigDecimal;

import com.cancha.model.Cancha;

public record CanchaDto(Long id, String nombre, String tipo, String tipoEtiqueta, boolean techada,
                        BigDecimal precioDia, BigDecimal precioNoche) {

    public static CanchaDto from(Cancha c) {
        return new CanchaDto(c.getId(), c.getNombre(), c.getTipo().name(), c.getTipo().etiqueta(),
            c.isTechada(), c.getPrecioDia(), c.getPrecioNoche());
    }
}
