import { api } from './client'

/** Aparta un turno de una hora. `hora` es la de inicio (21 = 21:00 a 22:00). */
export const crearReserva = ({ canchaId, fecha, hora }) =>
  api('/api/reservas', { method: 'POST', body: { canchaId, fecha, hora } })

export const misReservas = () => api('/api/reservas/mias')

export const cancelarReserva = (id) => api(`/api/reservas/${id}`, { method: 'DELETE' })

/** Solo administradores: todas las reservas confirmadas de un día. */
export const agendaDelDia = (fecha) => api(`/api/admin/agenda?fecha=${fecha}`)
