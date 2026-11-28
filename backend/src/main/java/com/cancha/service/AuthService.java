package com.cancha.service;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.cancha.config.NotFoundException;
import com.cancha.dto.AuthResponse;
import com.cancha.dto.LoginRequest;
import com.cancha.dto.RegisterRequest;
import com.cancha.dto.UserDto;
import com.cancha.model.Role;
import com.cancha.model.User;
import com.cancha.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse register(RegisterRequest request) {
        // Se busca normalizado, igual que lo guarda User.setEmail: si no, el UNIQUE de
        // la base saltaría con un 409 en vez de este mensaje claro.
        if (userRepository.existsByEmail(User.normalizarEmail(request.email()))) {
            throw new IllegalArgumentException("El email ya está registrado");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        userRepository.save(user);

        return new AuthResponse(jwtService.generateToken(user), UserDto.from(user));
    }

    public boolean existeEmail(String email) {
        return email != null && userRepository.existsByEmail(User.normalizarEmail(email));
    }

    public AuthResponse login(LoginRequest request) {
        // El mismo mensaje para correo inexistente y clave incorrecta: no revela qué falló.
        User user = userRepository.findByEmail(User.normalizarEmail(request.email()))
            .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Credenciales inválidas");
        }
        return new AuthResponse(jwtService.generateToken(user), UserDto.from(user));
    }

    /** El usuario de la sesión actual. El JWT lleva el email como subject. */
    public UserDto me(String email) {
        return userRepository.findByEmail(email)
            .map(UserDto::from)
            .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }
}
