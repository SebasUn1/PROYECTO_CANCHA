import { useState } from 'react'
import { useNavigate } from 'react-router-dom'

/** "Tengo un código": lleva a la reserva. El código llega por correo y se muestra al reservar. */
export default function ConsultarPage() {
  const navigate = useNavigate()
  const [codigo, setCodigo] = useState('')

  function buscar(e) {
    e.preventDefault()
    const limpio = codigo.trim().toUpperCase().replace(/\s+/g, '')
    if (limpio) navigate(`/reserva/${encodeURIComponent(limpio)}`)
  }

  return (
    <div className="centrado">
      <form className="tarjeta" onSubmit={buscar}>
        <h1>Consultar mi reserva</h1>
        <p className="nota">Escribe el número de reserva que aparece al reservar y en tu correo (por ejemplo, RES-AB12CD34).</p>
        <label className="campo" htmlFor="codigo">
          <span>Número de reserva</span>
          <input id="codigo" value={codigo} onChange={(e) => setCodigo(e.target.value)} placeholder="RES-XXXXXXXX"
            autoComplete="off" autoCapitalize="characters" required />
        </label>
        <button className="boton" type="submit">Ver mi reserva</button>
      </form>
    </div>
  )
}
