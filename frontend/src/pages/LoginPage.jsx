import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { login } from '../api/auth'
import { useAuth } from '../auth/AuthContext'
import Campo from '../components/Campo'

export default function LoginPage() {
  const auth = useAuth()
  const navigate = useNavigate()
  // Si vino desde una reserva a medias, vuelve ahí en vez de ir a "Mis reservas".
  const destino = useLocation().state?.from ?? '/mis-reservas'
  const [form, setForm] = useState({ email: '', password: '' })
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)

  const cambiar = (e) => setForm({ ...form, [e.target.name]: e.target.value })

  async function enviar(e) {
    e.preventDefault()
    setError('')
    setEnviando(true)
    try {
      auth.login(await login(form))
      navigate(destino, { replace: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="centrado">
      <form className="tarjeta" onSubmit={enviar}>
        <h1>Ingresar</h1>
        <Campo etiqueta="Correo" id="email" name="email" type="email" autoComplete="email"
          value={form.email} onChange={cambiar} required />
        <Campo etiqueta="Contraseña" id="password" name="password" type="password"
          autoComplete="current-password" value={form.password} onChange={cambiar} required />
        {error && <p className="error">{error}</p>}
        <button className="boton" type="submit" disabled={enviando}>
          {enviando ? 'Ingresando…' : 'Ingresar'}
        </button>
        <p className="nota">
          ¿No tienes cuenta? <Link to="/registro" state={{ from: destino }}>Créala aquí</Link>
        </p>
      </form>
    </div>
  )
}
