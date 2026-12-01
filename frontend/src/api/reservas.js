import { api } from './client'

/**
 * Aparta una o varias horas seguidas, sin cuenta. `hora` es la de inicio (21 = 21:00) y
 * `duracion` cuántas horas (1 a 3). Devuelve la reserva con su `codigo`.
 */
export const crearReserva = ({ canchaId, fecha, hora, duracion = 1, nombre, email, telefono, notas, deporte }) =>
  api('/api/reservas', {
    method: 'POST',
    body: { canchaId, fecha, hora, duracion, nombre, email, telefono, notas, deporte },
  })

/** La reserva de un cliente, por su código (sin datos de contacto). */
export const verReserva = (codigo) => api(`/api/reservas/${encodeURIComponent(codigo)}`)

/** Cancela con el código. Hasta 2 horas antes; después hay que llamar al administrador. */
export const cancelarReserva = (codigo) =>
  api(`/api/reservas/${encodeURIComponent(codigo)}`, { method: 'DELETE' })
