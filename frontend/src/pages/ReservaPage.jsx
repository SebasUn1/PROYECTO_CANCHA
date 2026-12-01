import { useState } from 'react'
import { etiquetaDeporte } from '../utils/deporte'
import { Link, useLocation, useParams } from 'react-router-dom'
import { cancelarReserva, verReserva } from '../api/reservas'
import EstadoCarga from '../components/EstadoCarga'
import { useCarga } from '../hooks/useCarga'
import { fechaCorta, rangoHora, soles } from '../utils/fechas'
import { enlaceWhatsApp, horaLima } from '../utils/pago'

/** "28/11/2026 17:17", en hora de Lima. */
function fechaHora(instante) {
  return new Intl.DateTimeFormat('es-PE', {
    timeZone: 'America/Lima', day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(instante)).replace(',', '')
}

const TITULOS = {
  PENDIENTE: 'Reserva por pagar',
  CONFIRMADA: 'Reserva confirmada',
  CANCELADA: 'Reserva cancelada',
  EXPIRADA: 'Reserva vencida',
}
const SELLOS = { PENDIENTE: '⏳', CONFIRMADA: '✓', CANCELADA: '✕', EXPIRADA: '⌛' }

/**
 * La reserva de un cliente, por su código. Es la pantalla que se ve al reservar ("¡Reserva
 * creada!"), la del botón "Ver detalles" del correo y donde se cancela. Sin cuenta, el
 * código es la llave: quien lo tiene puede verla y cancelarla. Nace "por pagar": el cliente
 * manda su comprobante por WhatsApp y un administrador la confirma.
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

  const estado = r.estado
  const porPagar = estado === 'PENDIENTE'
  const vigente = porPagar || estado === 'CONFIRMADA'
  const apagada = estado === 'CANCELADA' || estado === 'EXPIRADA'
  const telefono = r.sedeTelefono?.replace(/\s/g, '')
  const whatsapp = enlaceWhatsApp(r)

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
        <div className={`sello ${apagada ? 'cancelada' : porPagar ? 'pendiente' : ''}`} aria-hidden="true">
          {SELLOS[estado]}
        </div>
        <h1 className={apagada ? 'reserva-titulo cancelada' : 'reserva-titulo'}>
          {nueva && porPagar ? '¡Reserva creada!' : TITULOS[estado]}
        </h1>
        {nueva && porPagar && (
          <p className="suave">Tu horario quedó apartado. Te enviamos un correo con estos datos; guarda tu número de reserva.</p>
        )}

        <div className="reserva-detalle">
          <p className="reserva-numero">Número de reserva: <strong>{r.codigo}</strong></p>
          <dl>
            <div><dt>Sede</dt><dd>{r.sedeNombre}</dd></div>
            <div><dt>Cancha</dt><dd>{r.canchaNombre} ({r.canchaTipo})</dd></div>
            <div><dt>Deporte</dt><dd>{etiquetaDeporte(r.deporte)}</dd></div>
            <div><dt>Fecha</dt><dd>{fechaCorta(r.fecha)}</dd></div>
            <div><dt>Horario</dt><dd>{rangoHora(r.hora, r.duracion)}</dd></div>
            <div><dt>Duración</dt><dd>{r.duracion} {r.duracion === 1 ? 'hora' : 'horas'}</dd></div>
            <div><dt>Precio total</dt><dd className="reserva-precio">{soles(r.precio)}</dd></div>
          </dl>
          <p className="nota">Reservado el {fechaHora(r.creadaEn)}</p>
        </div>

        {porPagar && (
          <div className="aviso-pago">
            <h2>Instrucciones de pago</h2>
            <ol>
              <li>
                Tienes hasta las <strong>{r.venceEn ? horaLima(r.venceEn) : '—'}</strong> para enviar tu comprobante.
                Si no, el horario se libera.
              </li>
              <li>Envía el comprobante por WhatsApp{r.sedeTelefono && <> al <strong>{r.sedeTelefono}</strong></>}, con tu número de reserva.</li>
              <li>Un administrador confirmará tu reserva y te avisaremos por correo.</li>
            </ol>
            {whatsapp && (
              <p>
                <a className="boton whatsapp" href={whatsapp} target="_blank" rel="noreferrer">
                  Enviar comprobante por WhatsApp
                </a>
              </p>
            )}
            <p className="nota">
              Cuando te confirmen, esta página lo mostrará: <button type="button" className="enlace" onClick={recargar}>actualizar estado</button>.
            </p>
          </div>
        )}

        {estado === 'CONFIRMADA' && (
          <div className="aviso">
            <h2>¡Pago confirmado!</h2>
            <p>Si necesitas cancelar o cambiar tu reserva, llama al administrador para acordar la devolución.</p>
            {telefono && (
              <p><a className="boton secundario" href={`tel:${telefono}`}>📞 Llamar al administrador: {r.sedeTelefono}</a></p>
            )}
          </div>
        )}

        {estado === 'EXPIRADA' && (
          <div className="aviso">
            <h2>No recibimos tu pago a tiempo</h2>
            <p>El horario se liberó para otras personas. Si ya pagaste, escribe al administrador con tu número de reserva y lo revisamos.</p>
            {whatsapp && (
              <p><a className="boton whatsapp" href={whatsapp} target="_blank" rel="noreferrer">Escribir por WhatsApp</a></p>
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
          {vigente && !r.pasada && !confirmando && (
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
        {estado === 'CONFIRMADA' && !r.pasada && !r.cancelable && (
          <p className="nota centrado-texto">Faltan menos de 2 horas: ya no se puede cancelar desde la web, llama al administrador.</p>
        )}
      </div>
    </div>
  )
}
