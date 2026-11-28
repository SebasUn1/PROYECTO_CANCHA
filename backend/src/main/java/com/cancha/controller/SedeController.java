package com.cancha.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cancha.dto.DisponibilidadDto;
import com.cancha.dto.SedeDto;
import com.cancha.service.SedeService;

/** Rutas públicas (sin sesión): cualquiera puede ver sedes y horarios libres. */
@RestController
@RequestMapping("/api/sedes")
public class SedeController {

    private final SedeService sedeService;

    public SedeController(SedeService sedeService) {
        this.sedeService = sedeService;
    }

    @GetMapping
    public List<SedeDto> listar() {
        return sedeService.listar();
    }

    @GetMapping("/{slug}")
    public SedeDto obtener(@PathVariable String slug) {
        return sedeService.obtener(slug);
    }

    @GetMapping("/{slug}/disponibilidad")
    public DisponibilidadDto disponibilidad(@PathVariable String slug,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return sedeService.disponibilidad(slug, fecha);
    }
}
