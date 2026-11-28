import { api } from './client'

/** Ingreso del administrador. Devuelve { token, user }. No hay registro de clientes. */
export const login = ({ email, password }) =>
  api('/api/auth/login', { method: 'POST', body: { email, password } })
