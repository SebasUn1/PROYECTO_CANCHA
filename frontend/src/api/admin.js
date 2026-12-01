import { api } from './client'

/** Todo lo confirmado de un día: reservas, anotadas a mano y bloqueos. */
export const agendaDelDia = (fecha) => api(`/api/admin/agenda?fecha=${fecha}`)

/** Reservas de un rango (canceladas incluidas). Filtros opcionales: sede (slug), estado, q (texto). */
export function historial({ desde, hasta, sede, estado, q }) {
  const params = new URLSearchParams({ desde, hasta })
  if (sede) params.set('sede', sede)
  if (estado) params.set('estado', estado)
  if (q?.trim()) params.set('q', q.trim())
  return api(`/api/admin/historial?${params}`)
}

/** Anota una reserva a mano (alguien llamó o llegó al local). */
export const crearReservaManual = (datos) => api('/api/admin/reservas', { method: 'POST', body: datos })

/** Bloquea horas de una cancha (mantenimiento, torneo). */
export const bloquearHoras = (datos) => api('/api/admin/bloqueos', { method: 'POST', body: datos })

/** Confirma que el cliente pagó (ya viste su comprobante). El cliente recibe un correo. */
export const confirmarPago = (id) => api(`/api/admin/reservas/${id}/confirmar`, { method: 'POST' })

/** Cancela una reserva o quita un bloqueo (con todas sus horas). */
export const cancelarComoAdmin = (id) => api(`/api/admin/reservas/${id}`, { method: 'DELETE' })
