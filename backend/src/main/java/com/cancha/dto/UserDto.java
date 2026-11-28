package com.cancha.dto;

import com.cancha.model.Role;
import com.cancha.model.User;

/** Lo que sale de un usuario hacia el cliente. Nunca el passwordHash. */
public record UserDto(Long id, String name, String email, Role role) {

    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
