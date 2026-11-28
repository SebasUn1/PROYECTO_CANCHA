import { api } from './client'

/** Las sedes activas con sus canchas. Público: no necesita sesión. */
export const listarSedes = () => api('/api/sedes')

export const obtenerSede = (slug) => api(`/api/sedes/${encodeURIComponent(slug)}`)

/** La grilla de un día (`AAAA-MM-DD`): por cada cancha, cada hora LIBRE, OCUPADA o PASADA. */
export const disponibilidad = (slug, fecha) =>
  api(`/api/sedes/${encodeURIComponent(slug)}/disponibilidad?fecha=${fecha}`)
