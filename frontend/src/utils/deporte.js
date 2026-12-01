/** Para qué se alquila la cancha. Los valores son los mismos que acepta la API. */
export const DEPORTES = [
  { valor: 'FUTBOL', etiqueta: 'Fútbol' },
  { valor: 'VOLEY', etiqueta: 'Vóley' },
]

export function etiquetaDeporte(valor) {
  return DEPORTES.find((d) => d.valor === valor)?.etiqueta ?? 'Fútbol'
}
