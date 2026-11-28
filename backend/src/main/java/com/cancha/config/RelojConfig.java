package com.cancha.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * El reloj del negocio. Los turnos son "las 21:00 de Lima" sin importar dónde corra
 * el servidor (Render usa UTC): sin esto, a las 20:30 en Lima el servidor creería
 * que ya son las 01:30 del día siguiente y rechazaría o aceptaría turnos mal.
 * Inyectar el {@link Clock} también permite fijar la hora en un test.
 */
@Configuration
public class RelojConfig {

    @Bean
    public Clock reloj(@Value("${app.zona-horaria:America/Lima}") String zona) {
        return Clock.system(ZoneId.of(zona));
    }
}
