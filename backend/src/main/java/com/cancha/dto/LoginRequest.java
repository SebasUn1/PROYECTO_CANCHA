package com.cancha.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @NotBlank @Email String email,
    @NotBlank String password
) {

    /** Recorta el email antes de validarlo: un espacio del autocompletado no debe romper el login. */
    public LoginRequest {
        email = email == null ? null : email.trim();
    }
}
