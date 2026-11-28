import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { login } from '../../api/auth'
import { useAuth } from '../../auth/AuthContext'
import Campo from '../../components/Campo'

/** Ingreso del administrador. No hay "crear cuenta": el administrador lo define el servidor. */
export default function AdminLoginPage() {
  const auth = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ email: '', password: '' })
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)

  if (auth.session && auth.user?.role === 'ADMIN') return <Navigate to="/admin" replace />

  const cambiar = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  async function enviar(e) {
    e.preventDefault()
    setError('')
    setEnviando(true)
    try {
      auth.login(await login(form))
      navigate('/admin', { replace: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="centrado">
      <form className="tarjeta" onSubmit={enviar}>
        <h1>Administración</h1>
        <Campo etiqueta="Correo" id="email" name="email" type="email" autoComplete="username"
          value={form.email} onChange={cambiar} required />
        <Campo etiqueta="Contraseña" id="password" name="password" type="password"
          autoComplete="current-password" value={form.password} onChange={cambiar} required />
        {error && <p className="error" role="alert">{error}</p>}
        <button className="boton" type="submit" disabled={enviando}>
          {enviando ? 'Ingresando…' : 'Ingresar'}
        </button>
        <p className="nota"><Link to="/">Volver al sitio</Link></p>
      </form>
    </div>
  )
}
