/** Para qué se alquila la cancha. Los valores son los mismos que acepta la API. */
export const DEPORTES = [
  { valor: 'FUTBOL', etiqueta: 'Fútbol' },
  { valor: 'VOLEY', etiqueta: 'Vóley' },
]

/** El administrador también anota eventos (cumpleaños, torneos); un cliente de la web no puede pedirlos. */
export const DEPORTES_ADMIN = [...DEPORTES, { valor: 'EVENTO', etiqueta: 'Evento' }]

export function etiquetaDeporte(valor) {
  return DEPORTES_ADMIN.find((d) => d.valor === valor)?.etiqueta ?? 'Fútbol'
}
