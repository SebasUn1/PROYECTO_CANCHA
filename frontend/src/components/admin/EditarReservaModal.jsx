import { useEffect, useRef, useState } from 'react'
import { editarReserva } from '../../api/admin'
import { etiquetaDeporte } from '../../utils/deporte'
import { fechaCorta, rangoHora, soles } from '../../utils/fechas'

/**
 * Corrige una reserva confirmada o ya jugada: cuántas horas duró y cuánto se cobró en total.
 * Sirve para un partido que se alargó, o para un descuento o ajuste. El servidor revisa que las
 * horas nuevas estén libres y que no pasen del cierre.
 */
export default function EditarReservaModal({ reserva, onGuardado, onCerrar }) {
  const ref = useRef(null)
  const [duracion, setDuracion] = useState(reserva.duracion)
  const [precio, setPrecio] = useState(String(Number(reserva.precio)))
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const dialogo = ref.current
    if (dialogo && !dialogo.open) dialogo.showModal()
  }, [])

  async function enviar(e) {
    e.preventDefault()
    setEnviando(true)
    setError('')
    try {
      const cambios = {}
      if (Number(duracion) !== reserva.duracion) cambios.duracion = Number(duracion)
      if (Number(precio) !== Number(reserva.precio)) cambios.precio = Number(precio)
      if (Object.keys(cambios).length === 0) {
        onCerrar()
        return
      }
      await editarReserva(reserva.id, cambios)
      onGuardado()
    } catch (err) {
      setError(err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <dialog ref={ref} className="modal" aria-labelledby="editar-titulo" onClose={onCerrar}
      onClick={(e) => e.target === ref.current && onCerrar()}>
      <form onSubmit={enviar} className="modal-cuerpo">
        <h2 id="editar-titulo">Editar reserva</h2>
        <dl className="modal-resumen">
          <div><dt>Código</dt><dd>{reserva.codigo}</dd></div>
          <div><dt>Cliente</dt><dd>{reserva.cliente}</dd></div>
          <div><dt>Día</dt><dd>{fechaCorta(reserva.fecha)}</dd></div>
          <div><dt>Horario actual</dt><dd>{rangoHora(reserva.hora, reserva.duracion)} ({etiquetaDeporte(reserva.deporte)}, {soles(reserva.precio)})</dd></div>
        </dl>

        <div className="campos-fila">
          <label className="campo" htmlFor="e-duracion">
            <span>Horas</span>
            <input id="e-duracion" type="number" min="1" max="12" step="1" value={duracion} required
              onChange={(e) => setDuracion(e.target.value)} />
          </label>
          <label className="campo" htmlFor="e-precio">
            <span>Precio total (S/)</span>
            <input id="e-precio" type="number" inputMode="decimal" min="0" max="999999" step="0.01" value={precio} required
              onChange={(e) => setPrecio(e.target.value)} />
          </label>
        </div>
        <p className="nota">
          Si alargas la reserva, las horas nuevas deben estar libres y se suman a la tarifa de la cancha; después puedes
          ajustar el total. Si la acortas, se liberan las últimas horas.
        </p>

        {error && <p className="error" role="alert">{error}</p>}
        <div className="acciones modal-acciones">
          <button type="button" className="boton secundario" onClick={onCerrar}>Cancelar</button>
          <button type="submit" className="boton" disabled={enviando}>{enviando ? 'Guardando…' : 'Guardar cambios'}</button>
        </div>
      </form>
    </dialog>
  )
}
