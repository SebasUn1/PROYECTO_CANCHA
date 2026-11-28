import { useState } from 'react'
import { Link } from 'react-router-dom'
import { cancelarReserva, misReservas } from '../api/reservas'
import EstadoCarga from '../components/EstadoCarga'
import { useCarga } from '../hooks/useCarga'
import { fechaCorta, rangoHora, soles } from '../utils/fechas'

function FilaReserva({ reserva, onCancelada }) {
  const [confirmando, setConfirmando] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')

  async function cancelar() {
    setEnviando(true)
    setError('')
    try {
      await cancelarReserva(reserva.id)
      onCancelada()
    } catch (err) {
      setError(err.message)
      setConfirmando(false)
    } finally {
      setEnviando(false)
    }
  }

  const cancelada = reserva.estado === 'CANCELADA'
  return (
    <li className={cancelada ? 'reserva-fila cancelada' : 'reserva-fila'}>
      <div className="reserva-fecha">{fechaCorta(reserva.fecha)}</div>
      <div>
        <p className="reserva-hora">{rangoHora(reserva.hora)}</p>
        <p>
          <Link to={`/sedes/${reserva.sedeSlug}`}>{reserva.distrito}</Link>, {reserva.canchaNombre} ({reserva.canchaTipo})
        </p>
        <p className="suave">{soles(reserva.precio)} para pagar en el local</p>
        {error && <p className="error" role="alert">{error}</p>}
      </div>
      <div className="reserva-accion">
        {cancelada && <span className="estado estado-cancelada">Cancelada</span>}
        {!cancelada && reserva.cancelable && !confirmando && (
          <button type="button" className="boton secundario" onClick={() => setConfirmando(true)}>
            Cancelar reserva
          </button>
        )}
        {!cancelada && reserva.cancelable && confirmando && (
          <div className="acciones">
            <button type="button" className="boton peligro" onClick={cancelar} disabled={enviando}>
              {enviando ? 'Cancelando…' : 'Sí, cancelar'}
            </button>
            <button type="button" className="boton secundario" onClick={() => setConfirmando(false)}>
              No, mantener
            </button>
          </div>
        )}
        {!cancelada && !reserva.cancelable && <span className="estado estado-ok">Confirmada</span>}
        {!cancelada && !reserva.cancelable && (
          <p className="nota">Falta poco para el turno. Si necesitas cambiarlo, llama a la sede.</p>
        )}
      </div>
    </li>
  )
}

export default function MisReservasPage() {
  const { datos, error, cargando, recargar } = useCarga(misReservas, [])

  if (!datos) {
    return (
      <div className="contenedor seccion">
        <h1>Mis reservas</h1>
        <EstadoCarga cargando={cargando} error={error} onReintentar={recargar} />
      </div>
    )
  }

  const proximas = datos.filter((r) => r.estado === 'CONFIRMADA' && !r.pasada)
    .sort((a, b) => `${a.fecha}${String(a.hora).padStart(2, '0')}`.localeCompare(`${b.fecha}${String(b.hora).padStart(2, '0')}`))
  const historial = datos.filter((r) => !proximas.includes(r))

  return (
    <div className="contenedor seccion">
      <h1>Mis reservas</h1>

      <h2 className="subtitulo">Próximas</h2>
      {proximas.length === 0 ? (
        <div className="estado-vacio">
          <p>Todavía no tienes reservas pendientes. Elige una sede y aparta tu próximo partido.</p>
          <Link className="boton" to="/#sedes">Ver las sedes</Link>
        </div>
      ) : (
        <ul className="reservas-lista">
          {proximas.map((r) => <FilaReserva key={r.id} reserva={r} onCancelada={recargar} />)}
        </ul>
      )}

      {historial.length > 0 && (
        <>
          <h2 className="subtitulo">Historial</h2>
          <ul className="reservas-lista">
            {historial.map((r) => <FilaReserva key={r.id} reserva={{ ...r, cancelable: false }} onCancelada={recargar} />)}
          </ul>
        </>
      )}
    </div>
  )
}
