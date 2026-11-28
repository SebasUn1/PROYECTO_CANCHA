package com.miapp.dto;

import com.miapp.model.Role;
import com.miapp.model.User;

/** Lo que sale de un usuario hacia el cliente. Nunca el passwordHash. */
public record UserDto(Long id, String name, String email, Role role) {

    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
