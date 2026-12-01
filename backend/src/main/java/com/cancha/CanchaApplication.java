package com.cancha;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CanchaApplication {

    public static void main(String[] args) {
        SpringApplication.run(CanchaApplication.class, args);
    }
}
