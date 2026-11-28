package com.cancha.model;

/** Formato de juego de una cancha. Se guarda como texto (F5, F6, F7). */
public enum TipoCancha {
    F5("Fútbol 5"),
    F6("Fútbol 6"),
    F7("Fútbol 7");

    private final String etiqueta;

    TipoCancha(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
