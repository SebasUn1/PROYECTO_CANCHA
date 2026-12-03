package com.cancha.model;

/**
 * Para qué se alquila la cancha. La misma cancha sirve para fútbol y para vóley: no cambia el
 * horario ni el precio base, solo se anota para que el local sepa cómo armarla. Un EVENTO
 * (cumpleaños, torneo) no se reserva en la web: lo coordina el administrador y lo anota a mano.
 */
public enum Deporte {
    FUTBOL("Fútbol"),
    VOLEY("Vóley"),
    // Solo lo anota el administrador (cumpleaños, torneos, empresas): el precio se acuerda aparte.
    EVENTO("Evento");

    private final String etiqueta;

    Deporte(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Un valor vacío o ausente es fútbol (lo que se reservaba hasta ahora); uno desconocido es un error. */
    public static Deporte desde(String texto) {
        if (texto == null || texto.isBlank()) {
            return FUTBOL;
        }
        try {
            return valueOf(texto.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Deporte no válido. Elige fútbol, vóley o evento");
        }
    }
}
