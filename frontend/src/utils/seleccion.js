import { MAX_DURACION } from './fechas'

/**
 * Lo elegido en la grilla: horas seguidas de UNA cancha, `{ canchaId, inicio, duracion }`
 * (o null si no hay nada). Cada toque en una celda libre lo ajusta:
 *  - celda de otra cancha, o que no toca lo elegido: empieza una selección nueva de 1 hora;
 *  - la hora pegada al final o al inicio: la amplía (hasta `max` horas);
 *  - una hora ya elegida: la quita (si era la única, no queda nada).
 * Solo se pueden tocar celdas libres, así que ampliar nunca cruza una hora ocupada.
 */
export function alternarSeleccion(seleccion, canchaId, hora, max = MAX_DURACION) {
  const nueva = { canchaId, inicio: hora, duracion: 1 }
  if (!seleccion || seleccion.canchaId !== canchaId) return nueva

  const { inicio, duracion } = seleccion
  const fin = inicio + duracion // primera hora que NO está elegida
  if (hora >= inicio && hora < fin) {
    if (duracion === 1) return null
    if (hora === fin - 1) return { canchaId, inicio, duracion: duracion - 1 }
    if (hora === inicio) return { canchaId, inicio: inicio + 1, duracion: duracion - 1 }
    return nueva // una hora del medio: se queda solo con esa
  }
  if (hora === fin && duracion < max) return { canchaId, inicio, duracion: duracion + 1 }
  if (hora === inicio - 1 && duracion < max) return { canchaId, inicio: hora, duracion: duracion + 1 }
  return nueva
}

/** ¿Esa hora de esa cancha está dentro de lo elegido? */
export const estaElegida = (seleccion, canchaId, hora) =>
  seleccion?.canchaId === canchaId && hora >= seleccion.inicio && hora < seleccion.inicio + seleccion.duracion
