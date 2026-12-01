package com.cancha.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.cancha.dto.AdminReservaRequest;
import com.cancha.dto.BloqueoRequest;
import com.cancha.dto.ReservaDto;
import com.cancha.service.ReservaService;

import jakarta.validation.Valid;

/** El panel del administrador. SecurityConfig exige el rol ADMIN para todo /api/admin/**. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ReservaService reservaService;

    public AdminController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @GetMapping("/agenda")
    public List<ReservaDto> agenda(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return reservaService.agenda(fecha);
    }

    @GetMapping("/historial")
    public List<ReservaDto> historial(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String sede,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q) {
        return reservaService.historial(desde, hasta, sede, estado, q);
    }

    @PostMapping("/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaDto crearManual(@Valid @RequestBody AdminReservaRequest request) {
        return reservaService.crearManual(request);
    }

    @PostMapping("/bloqueos")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaDto bloquear(@Valid @RequestBody BloqueoRequest request) {
        return reservaService.bloquear(request);
    }

    /** Confirma el pago de una reserva de la web (con todas sus horas) y avisa al cliente por correo. */
    @PostMapping("/reservas/{id}/confirmar")
    public ReservaDto confirmar(@PathVariable Long id) {
        return reservaService.confirmarComoAdmin(id);
    }

    /** Cancela una reserva o quita un bloqueo (con todas sus horas). */
    @DeleteMapping("/reservas/{id}")
    public ReservaDto cancelar(@PathVariable Long id) {
        return reservaService.cancelarComoAdmin(id);
    }
}
