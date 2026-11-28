package com.cancha.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.cancha.dto.ReservaDto;
import com.cancha.dto.ReservaRequest;
import com.cancha.service.LimitadorConsultas;
import com.cancha.service.ReservaService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Lo público de las reservas: sin cuenta. Quien reserva recibe un código y con él ve o
 * cancela su reserva. Como no hay sesión que proteja estas rutas, se frenan por IP: crear
 * (para que nadie llene el calendario) y consultar el código (para que no se pueda adivinar).
 */
@RestController
@RequestMapping("/api/reservas")
public class ReservaController {

    static final int RESERVAS_POR_MINUTO_Y_IP = 10;
    static final int CONSULTAS_POR_MINUTO_Y_IP = 30;
    static final int CANCELACIONES_POR_MINUTO_Y_IP = 10;

    private final ReservaService reservaService;
    private final LimitadorConsultas limitador;

    public ReservaController(ReservaService reservaService, LimitadorConsultas limitador) {
        this.reservaService = reservaService;
        this.limitador = limitador;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaDto crear(@Valid @RequestBody ReservaRequest request, HttpServletRequest http) {
        limitador.registrarUso("reserva:" + http.getRemoteAddr(), RESERVAS_POR_MINUTO_Y_IP,
            "Demasiadas reservas desde tu conexión. Espera un minuto y prueba de nuevo.");
        return reservaService.crear(request);
    }

    @GetMapping("/{codigo}")
    public ReservaDto ver(@PathVariable String codigo, HttpServletRequest http) {
        limitador.registrarUso("codigo:" + http.getRemoteAddr(), CONSULTAS_POR_MINUTO_Y_IP,
            "Demasiadas consultas. Espera un minuto y prueba de nuevo.");
        return reservaService.ver(codigo);
    }

    @DeleteMapping("/{codigo}")
    public ReservaDto cancelar(@PathVariable String codigo, HttpServletRequest http) {
        limitador.registrarUso("cancelar:" + http.getRemoteAddr(), CANCELACIONES_POR_MINUTO_Y_IP,
            "Demasiados intentos. Espera un minuto y prueba de nuevo.");
        return reservaService.cancelarPorCodigo(codigo);
    }
}
