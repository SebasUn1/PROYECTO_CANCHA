import { useEffect, useRef, useState } from 'react'
import { DEPORTES } from '../utils/deporte'
import { fechaCorta, rangoHora, soles } from '../utils/fechas'
import { MINUTOS_PAGO } from '../utils/pago'

/**
 * "Confirmar reserva": se abre desde la barra inferior. La cancha, el día y las horas ya
 * están elegidos en la grilla; aquí solo se dejan los datos de contacto. Usa <dialog>
 * nativo: el navegador se encarga del foco, de Escape y del fondo oscuro.
 */
export default function ModalReserva({ sede, cancha, fecha, inicio, duracion, total, enviando, error, onConfirmar, onCerrar }) {
  const ref = useRef(null)
  const [nombre, setNombre] = useState('')
  const [email, setEmail] = useState('')
  const [telefono, setTelefono] = useState('')
  const [notas, setNotas] = useState('')
  const [deporte, setDeporte] = useState('FUTBOL')

  useEffect(() => {
    const dialogo = ref.current
    if (dialogo && !dialogo.open) dialogo.showModal()
  }, [])

  function enviar(e) {
    e.preventDefault()
    onConfirmar({ nombre: nombre.trim(), email: email.trim(), telefono, deporte, notas: notas.trim() || undefined })
  }

  return (
    <dialog
      ref={ref}
      className="modal"
      aria-labelledby="modal-titulo"
      onClose={onCerrar}
      // Un clic en el fondo oscuro (fuera del cuadro) cierra, como Escape.
      onClick={(e) => e.target === ref.current && onCerrar()}
    >
      <form onSubmit={enviar} className="modal-cuerpo">
        <h2 id="modal-titulo">Confirmar reserva</h2>

        <dl className="modal-resumen">
          <div><dt>Sede</dt><dd>{sede.nombre}</dd></div>
          <div><dt>Cancha</dt><dd>{cancha.nombre} ({cancha.tipoEtiqueta})</dd></div>
          <div><dt>Día</dt><dd>{fechaCorta(fecha)}</dd></div>
          <div><dt>Horario</dt><dd>{rangoHora(inicio, duracion)} ({duracion === 1 ? '1 hora' : `${duracion} horas`})</dd></div>
        </dl>

        <fieldset className="deporte-opciones">
          <legend>¿Para qué deporte? *</legend>
          {DEPORTES.map((d) => (
            <label key={d.valor} className={deporte === d.valor ? "opcion activa" : "opcion"}>
              <input type="radio" name="deporte" value={d.valor} checked={deporte === d.valor}
                onChange={() => setDeporte(d.valor)} />
              {d.etiqueta}
            </label>
          ))}
          <small className="suave">¿Un cumpleaños, torneo u otro evento? Escríbenos por WhatsApp: se coordina aparte.</small>
        </fieldset>

        <label className="campo" htmlFor="res-nombre">
          <span>Nombre completo *</span>
          <input id="res-nombre" value={nombre} onChange={(e) => setNombre(e.target.value)}
            required maxLength={120} autoComplete="name" />
        </label>
        <label className="campo" htmlFor="res-email">
          <span>Correo * <small>(te enviamos tu código de reserva)</small></span>
          <input id="res-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)}
            required maxLength={160} autoComplete="email" />
        </label>
        <label className="campo" htmlFor="res-telefono">
          <span>Teléfono * <small>(9 dígitos)</small></span>
          <input id="res-telefono" type="tel" inputMode="numeric" value={telefono}
            onChange={(e) => setTelefono(e.target.value.replace(/\D/g, '').slice(0, 9))}
            required pattern="\d{9}" title="9 dígitos, sin espacios" autoComplete="tel-national" />
        </label>
        <label className="campo" htmlFor="res-notas">
          <span>Notas (opcional)</span>
          <textarea id="res-notas" value={notas} onChange={(e) => setNotas(e.target.value)} maxLength={300} rows={2} />
        </label>

        <p className="modal-total">
          <span>Total</span> <strong>{soles(total)}</strong>
        </p>
        <div className="aviso-pago">
          <h3>Instrucciones de pago</h3>
          <ol>
            <li>Tendrás <strong>{MINUTOS_PAGO} minutos</strong> para enviar tu comprobante.</li>
            {sede.telefono && (
              <li>Envíalo por WhatsApp al <strong>{sede.telefono}</strong>.</li>
            )}
            <li>Un administrador confirmará tu reserva.</li>
          </ol>
        </div>

        {error && <p className="error" role="alert">{error}</p>}

        <div className="acciones modal-acciones">
          <button type="button" className="boton secundario" onClick={onCerrar}>Cancelar</button>
          <button type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Reservando…' : 'Confirmar reserva'}
          </button>
        </div>
      </form>
    </dialog>
  )
}
