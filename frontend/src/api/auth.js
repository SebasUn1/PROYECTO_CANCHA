import { api } from './client'

/** Crea la cuenta y devuelve { token, user }. */
export const register = ({ name, email, password }) =>
  api('/api/auth/register', { method: 'POST', body: { name, email, password } })

export const login = ({ email, password }) =>
  api('/api/auth/login', { method: 'POST', body: { email, password } })

/** ¿Ese correo ya tiene cuenta? El backend limita la frecuencia por IP. */
export const existeEmail = (email) => api(`/api/auth/existe?email=${encodeURIComponent(email)}`)
