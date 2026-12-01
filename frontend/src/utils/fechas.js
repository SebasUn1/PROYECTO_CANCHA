/**
 * Fechas del negocio. Todo se maneja como texto `AAAA-MM-DD` en hora de Lima, igual
 * que el backend: así "hoy" no cambia según la zona horaria del navegador de quien
 * mira la página (alguien de viaje vería otro día y reservaría el turno equivocado).
 */

const ZONA = 'America/Lima'
const DIAS = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb']
const MESES = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic']

/** La fecha de hoy en Lima, como `AAAA-MM-DD`. */
export function hoyEnLima(ahora = new Date()) {
  return new Intl.DateTimeFormat('en-CA', { timeZone: ZONA }).format(ahora)
}

/** La hora (0-23) que marca el reloj en Lima. */
export function horaEnLima(ahora = new Date()) {
  return Number(
    new Intl.DateTimeFormat('en-GB', { timeZone: ZONA, hour: '2-digit', hourCycle: 'h23' }).format(ahora),
  )
}

/** Los minutos transcurridos desde la medianoche en Lima (14:30 → 870). */
export function minutosEnLima(ahora = new Date()) {
  const [h, m] = new Intl.DateTimeFormat('en-GB', { timeZone: ZONA, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
    .format(ahora).split(':').map(Number)
  return h * 60 + m
}

function partes(fecha) {
  const [anio, mes, dia] = fecha.split('-').map(Number)
  return { anio, mes, dia }
}

/** Suma (o resta) días a una fecha `AAAA-MM-DD`. Se hace en UTC para evitar saltos de horario. */
export function sumarDias(fecha, cantidad) {
  const { anio, mes, dia } = partes(fecha)
  return new Date(Date.UTC(anio, mes - 1, dia + cantidad)).toISOString().slice(0, 10)
}

/** Una lista de `cantidad` fechas consecutivas desde `desde`. */
export function diasDesde(desde, cantidad) {
  return Array.from({ length: cantidad }, (_, i) => sumarDias(desde, i))
}

/** Las partes de una fecha para dibujarla en el selector de días. */
export function partesDeDia(fecha, hoy) {
  const { anio, mes, dia } = partes(fecha)
  const semana = new Date(Date.UTC(anio, mes - 1, dia)).getUTCDay()
  let relativo = null
  // Sin `hoy` (por ejemplo en fechaCorta) no hay nada con qué comparar.
  if (hoy) {
    if (fecha === hoy) relativo = 'Hoy'
    else if (fecha === sumarDias(hoy, 1)) relativo = 'Mañana'
  }
  return { diaSemana: DIAS[semana], numero: dia, mes: MESES[mes - 1], relativo }
}

/** "sáb 28 nov", con la primera letra en mayúscula. */
export function fechaCorta(fecha) {
  const { diaSemana, numero, mes } = partesDeDia(fecha, '')
  return `${diaSemana[0].toUpperCase()}${diaSemana.slice(1)} ${numero} ${mes}`
}

/** "21:00". */
export function formatoHora(hora) {
  return `${String(hora % 24).padStart(2, '0')}:00`
}

/** "21:00 a 22:00". Con `duracion` de varias horas, el fin se corre: "21:00 a 23:00". */
export function rangoHora(hora, duracion = 1) {
  return `${formatoHora(hora)} a ${formatoHora(hora + duracion)}`
}

/** "S/ 110" (sin decimales si es entero). */
export function soles(monto) {
  const n = Number(monto)
  return `S/ ${Number.isInteger(n) ? n : n.toFixed(2)}`
}

/** Lo más que dura una reserva (en horas seguidas). Debe coincidir con el backend. */
export const MAX_DURACION = 3
