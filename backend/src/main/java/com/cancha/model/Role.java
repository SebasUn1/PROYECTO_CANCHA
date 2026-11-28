package com.cancha.model;

/**
 * Solo hay administradores: los clientes reservan sin cuenta. El administrador no se
 * registra por la API; se crea al arrancar desde ADMIN_EMAIL y ADMIN_PASSWORD.
 */
public enum Role {
    ADMIN
}
