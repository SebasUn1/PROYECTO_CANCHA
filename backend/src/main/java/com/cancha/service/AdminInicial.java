package com.cancha.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.cancha.model.Role;
import com.cancha.model.User;
import com.cancha.repository.UserRepository;

/**
 * Crea (o actualiza) al administrador al arrancar, con ADMIN_EMAIL y ADMIN_PASSWORD. No hay
 * registro por la API: así no existe ninguna ruta pública que cree cuentas, y la clave real
 * vive solo en las variables de entorno del servidor, nunca en el repositorio.
 *
 * <p>Las variables son la fuente de verdad: si cambias ADMIN_PASSWORD y reinicias, la clave
 * cambia. Si faltan, la app arranca igual (los clientes reservan sin cuenta) pero nadie
 * puede entrar al panel.
 */
@Component
public class AdminInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInicial.class);
    static final int LARGO_MINIMO_CLAVE = 10;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String clave;

    public AdminInicial(UserRepository userRepository, PasswordEncoder passwordEncoder,
                        @Value("${app.admin.email:}") String email, @Value("${app.admin.password:}") String clave) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.clave = clave;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() && clave.isBlank()) {
            log.warn("ADMIN_EMAIL y ADMIN_PASSWORD no están definidas: no hay acceso al panel de administración.");
            return;
        }
        if (email.isBlank() || clave.length() < LARGO_MINIMO_CLAVE) {
            // Mejor no arrancar que dejar un administrador con una clave débil o a medias.
            throw new IllegalStateException("ADMIN_EMAIL es obligatorio y ADMIN_PASSWORD debe tener al menos "
                + LARGO_MINIMO_CLAVE + " caracteres.");
        }
        String correo = User.normalizarEmail(email);
        User admin = userRepository.findByEmail(correo).orElseGet(() -> {
            User nuevo = new User();
            nuevo.setName("Administrador");
            nuevo.setEmail(correo);
            return nuevo;
        });
        admin.setRole(Role.ADMIN);
        if (admin.getPasswordHash() == null || !passwordEncoder.matches(clave, admin.getPasswordHash())) {
            admin.setPasswordHash(passwordEncoder.encode(clave));
        }
        userRepository.save(admin);
        log.info("Administrador listo.");
    }
}
