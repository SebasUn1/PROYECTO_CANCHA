package com.cancha.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.cancha.dto.AuthResponse;
import com.cancha.dto.LoginRequest;
import com.cancha.dto.RegisterRequest;
import com.cancha.dto.UserDto;
import com.cancha.model.User;
import com.cancha.service.AuthService;
import com.cancha.service.LimitadorConsultas;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final int INTENTOS_LOGIN_POR_CUENTA = 10;
    static final int INTENTOS_LOGIN_POR_IP = 60;

    private final AuthService authService;
    private final LimitadorConsultas limitador;

    public AuthController(AuthService authService, LimitadorConsultas limitador) {
        this.authService = authService;
        this.limitador = limitador;
    }

    /** ¿Ese correo ya tiene cuenta? Con límite por IP para que no sirva para enumerar correos. */
    @GetMapping("/existe")
    public Map<String, Boolean> existe(@RequestParam String email, HttpServletRequest request) {
        limitador.registrarUso("existe:" + request.getRemoteAddr());
        return Map.of("existe", authService.existeEmail(email));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /**
     * Dos topes: por cuenta desde una IP (frena a quien ataca a una persona sin dejarla
     * afuera a ella) y por IP, más holgado (frena a quien recorre muchas cuentas).
     */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String mensaje = "Demasiados intentos de ingreso. Espera un minuto y prueba de nuevo.";
        String ip = http.getRemoteAddr();
        limitador.registrarUso("login-ip:" + ip, INTENTOS_LOGIN_POR_IP, mensaje);
        limitador.registrarUso("login:" + User.normalizarEmail(request.email()) + "|" + ip,
            INTENTOS_LOGIN_POR_CUENTA, mensaje);
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserDto me(Authentication authentication) {
        return authService.me(authentication.getName());
    }
}
