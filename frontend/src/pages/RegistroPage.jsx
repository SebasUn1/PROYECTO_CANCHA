import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { register } from '../api/auth'
import { useAuth } from '../auth/AuthContext'
import Campo from '../components/Campo'
import evaluarContrasena from '../utils/fuerzaContrasena'

export default function RegistroPage() {
  const auth = useAuth()
  const navigate = useNavigate()
  const destino = useLocation().state?.from ?? '/mis-reservas'
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)

  const cambiar = (e) => setForm({ ...form, [e.target.name]: e.target.value })
  const fuerza = evaluarContrasena(form.password, { email: form.email })

  async function enviar(e) {
    e.preventDefault()
    setError('')
    setEnviando(true)
    try {
      auth.login(await register(form))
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
        <h1>Crear cuenta</h1>
        <Campo etiqueta="Nombre" id="name" name="name" autoComplete="name"
          value={form.name} onChange={cambiar} required />
        <Campo etiqueta="Correo" id="email" name="email" type="email" autoComplete="email"
          value={form.email} onChange={cambiar} required />
        <Campo etiqueta="Contraseña" id="password" name="password" type="password"
          autoComplete="new-password" value={form.password} onChange={cambiar} required minLength={8} />
        {fuerza && (
          <p className="nota">
            Seguridad: <strong>{fuerza.etiqueta}</strong>
            {fuerza.sugerencia && ` · ${fuerza.sugerencia}`}
          </p>
        )}
        {error && <p className="error">{error}</p>}
        <button className="boton" type="submit" disabled={enviando || (fuerza && !fuerza.cumpleMinimo)}>
          {enviando ? 'Creando…' : 'Crear cuenta'}
        </button>
        <p className="nota">
          ¿Ya tienes cuenta? <Link to="/login" state={{ from: destino }}>Ingresa</Link>
        </p>
      </form>
    </div>
  )
}
