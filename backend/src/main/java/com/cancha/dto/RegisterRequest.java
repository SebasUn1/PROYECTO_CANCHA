package com.cancha.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** El rol no viaja en el registro: toda cuenta nueva es USER. */
public record RegisterRequest(
    @NotBlank @Size(max = 120) String name,
    @NotBlank @Email String email,
    @NotBlank @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres") String password
) {

    public RegisterRequest {
        email = email == null ? null : email.trim();
    }
}
