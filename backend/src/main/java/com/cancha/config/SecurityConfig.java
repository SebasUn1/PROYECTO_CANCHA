package com.cancha.config;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> {})
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // /me es la única ruta de /api/auth que necesita sesión. Va ANTES del
                // permitAll de /api/auth/**: Spring toma la primera regla que coincide, y
                // sin esto una petición sin token entraba al controlador con
                // authentication = null y respondía 500 en vez de 401.
                .requestMatchers("/api/auth/me").authenticated()
                // Ver sedes y horarios libres es público. Solo GET.
                .requestMatchers(HttpMethod.GET, "/api/sedes", "/api/sedes/**").permitAll()
                // Los clientes no tienen cuenta: crean su reserva y la ven o cancelan con su
                // código. El abuso se frena con límites por IP en ReservaController.
                .requestMatchers(HttpMethod.POST, "/api/reservas").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/reservas/*").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/api/reservas/*").permitAll()
                // El panel es solo para el administrador (lo crea AdminInicial al arrancar).
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // /error se atiende en un dispatch aparte donde JwtAuthFilter no corre
                // (OncePerRequestFilter lo saltea). Si lo dejamos protegido, cualquier
                // error del servidor le llega al cliente como un 401 engañoso.
                .requestMatchers("/api/auth/**", "/actuator/health/**", "/error",
                                 "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .anyRequest().authenticated()
            )
            // Sin esto, una request sin token termina en la página de error por defecto;
            // la API responde siempre JSON {"error": "..."}.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "No autenticado"))
                .accessDeniedHandler((request, response, deniedException) ->
                    writeError(response, HttpServletResponse.SC_FORBIDDEN, "Acceso denegado"))
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
