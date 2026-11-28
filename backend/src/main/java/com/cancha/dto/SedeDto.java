package com.cancha.dto;

import java.util.List;

import com.cancha.model.Sede;

public record SedeDto(Long id, String slug, String nombre, String distrito, String direccion, String referencia,
                      String telefono, String descripcion, List<String> servicios, int horaApertura,
                      int horaCierre, int horaNoche, List<CanchaDto> canchas) {

    public static SedeDto from(Sede s) {
        return new SedeDto(s.getId(), s.getSlug(), s.getNombre(), s.getDistrito(), s.getDireccion(),
            s.getReferencia(), s.getTelefono(), s.getDescripcion(), s.getServicios(), s.getHoraApertura(),
            s.getHoraCierre(), s.getHoraNoche(), s.getCanchasActivas().stream().map(CanchaDto::from).toList());
    }
}
