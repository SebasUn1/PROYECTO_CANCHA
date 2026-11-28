package com.cancha.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.cancha.dto.ReservaDto;
import com.cancha.dto.ReservaRequest;
import com.cancha.service.ReservaService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class ReservaController {

    private final ReservaService reservaService;

    public ReservaController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @PostMapping("/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaDto crear(Authentication authentication, @Valid @RequestBody ReservaRequest request) {
        return reservaService.crear(authentication.getName(), request);
    }

    @GetMapping("/reservas/mias")
    public List<ReservaDto> mias(Authentication authentication) {
        return reservaService.mias(authentication.getName());
    }

    @DeleteMapping("/reservas/{id}")
    public ReservaDto cancelar(Authentication authentication, @PathVariable Long id) {
        return reservaService.cancelar(authentication.getName(), id);
    }

    /** El permiso (solo ADMIN) lo valida el service, no esta ruta. */
    @GetMapping("/admin/agenda")
    public List<ReservaDto> agenda(Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return reservaService.agenda(authentication.getName(), fecha);
    }
}
