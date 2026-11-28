import { useState } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { cancelarReserva, verReserva } from '../api/reservas'
import EstadoCarga from '../components/EstadoCarga'
import { useCarga } from '../hooks/useCarga'
import { fechaCorta, rangoHora, soles } from '../utils/fechas'

/** "28/11/2026 17:17", en hora de Lima. */
function fechaHora(instante) {
  return new Intl.DateTimeFormat('es-PE', {
    timeZone: 'America/Lima', day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(instante)).replace(',', '')
}

/**
 * La reserva de un cliente, por su código. Es la pantalla que se ve al reservar ("¡Reserva
 * creada!"), la del botón "Ver detalles" del correo y donde se cancela. Sin cuenta, el
 * código es la llave: quien lo tiene puede verla y cancelarla.
 */
export default function ReservaPage() {
  const { codigo } = useParams()
  const nueva = useLocation().state?.nueva === true
  const { datos: r, error, cargando, recargar } = useCarga(() => verReserva(codigo), [codigo])
  const [confirmando, setConfirmando] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [errorCancelar, setErrorCancelar] = useState('')

  if (!r) {
    return (
      <div className="contenedor seccion">
        <EstadoCarga cargando={cargando} error={error} onReintentar={recargar} />
        {error && <p><Link to="/reserva">Probar con otro código</Link> · <Link to="/">Ir al inicio</Link></p>}
      </div>
    )
  }

  const cancelada = r.estado === 'CANCELADA'
  const telefono = r.sedeTelefono?.replace(/\s/g, '')

  async function cancelar() {
    setEnviando(true)
    setErrorCancelar('')
    try {
      await cancelarReserva(r.codigo)
      setConfirmando(false)
      recargar()
    } catch (err) {
      setErrorCancelar(err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="contenedor seccion reserva-pagina">
      <div className="reserva-tarjeta">
        <div className={cancelada ? 'sello cancelada' : 'sello'} aria-hidden="true">{cancelada ? '✕' : '✓'}</div>
        <h1 className={cancelada ? 'reserva-titulo cancelada' : 'reserva-titulo'}>
          {cancelada ? 'Reserva cancelada' : nueva ? '¡Reserva creada!' : 'Tu reserva'}
        </h1>
        {nueva && !cancelada && (
          <p className="suave">Tu reserva ha sido registrada. Te enviamos un correo con estos datos; guarda tu número de reserva.</p>
        )}

        <div className="reserva-detalle">
          <p className="reserva-numero">Número de reserva: <strong>{r.codigo}</strong></p>
          <dl>
            <div><dt>Sede</dt><dd>{r.sedeNombre}</dd></div>
            <div><dt>Cancha</dt><dd>{r.canchaNombre} ({r.canchaTipo})</dd></div>
            <div><dt>Fecha</dt><dd>{fechaCorta(r.fecha)}</dd></div>
            <div><dt>Horario</dt><dd>{rangoHora(r.hora, r.duracion)}</dd></div>
            <div><dt>Duración</dt><dd>{r.duracion} {r.duracion === 1 ? 'hora' : 'horas'}</dd></div>
            <div><dt>Precio total</dt><dd className="reserva-precio">{soles(r.precio)}</dd></div>
          </dl>
          <p className="nota">Reservado el {fechaHora(r.creadaEn)}</p>
        </div>

        {!cancelada && (
          <div className="aviso">
            <h2>¡Importante!</h2>
            <p>El pago se hace en el local. Si ya pagaste y necesitas cancelar o cambiar tu reserva, llama al administrador para acordar la devolución.</p>
            {telefono && (
              <p><a className="boton secundario" href={`tel:${telefono}`}>📞 Llamar al administrador: {r.sedeTelefono}</a></p>
            )}
          </div>
        )}

        {errorCancelar && (
          <div className="error" role="alert">
            <p>{errorCancelar}</p>
            {telefono && <p><a href={`tel:${telefono}`}>Llamar al administrador: {r.sedeTelefono}</a></p>}
          </div>
        )}

        <div className="acciones centradas">
          <Link className="boton" to="/">Nueva reserva</Link>
          {!cancelada && !r.pasada && !confirmando && (
            <button type="button" className="boton secundario" onClick={() => setConfirmando(true)}>
              Desistir de mi reserva
            </button>
          )}
          {confirmando && (
            <>
              <button type="button" className="boton peligro" onClick={cancelar} disabled={enviando}>
                {enviando ? 'Cancelando…' : 'Sí, cancelar mi reserva'}
              </button>
              <button type="button" className="boton secundario" onClick={() => setConfirmando(false)}>
                No, mantenerla
              </button>
            </>
          )}
        </div>
        {!cancelada && !r.pasada && !r.cancelable && (
          <p className="nota centrado-texto">Faltan menos de 2 horas: ya no se puede cancelar desde la web, llama al administrador.</p>
        )}
      </div>
    </div>
  )
}
