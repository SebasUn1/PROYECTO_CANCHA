import { useEffect, useRef, useState } from 'react'
import { bloquearHoras, crearReservaManual } from '../../api/admin'
import { DEPORTES_ADMIN } from '../../utils/deporte'
import { formatoHora, hoyEnLima, soles } from '../../utils/fechas'
import { tarifaTotal } from '../../utils/precio'

/**
 * Formulario del panel para dos cosas parecidas: anotar una reserva a mano (alguien llamó
 * o llegó al local) o bloquear horas de una cancha (mantenimiento, torneo). Las dos ocupan
 * el horario; el servidor rechaza si ya hay algo en esas horas.
 */
export default function FormularioAdmin({ modo, sedes, fechaInicial, onGuardado, onCerrar }) {
  const ref = useRef(null)
  const bloqueo = modo === 'bloqueo'
  const [sedeId, setSedeId] = useState(sedes[0]?.id)
  const sede = sedes.find((s) => s.id === Number(sedeId)) ?? sedes[0]
  const [canchaId, setCanchaId] = useState(sede.canchas[0]?.id)
  const [fecha, setFecha] = useState(fechaInicial)
  const [hora, setHora] = useState(sede.horaApertura)
  const [duracion, setDuracion] = useState(1)
  const [nombre, setNombre] = useState('')
  const [telefono, setTelefono] = useState('')
  const [email, setEmail] = useState('')
  const [texto, setTexto] = useState('') // notas (manual) o motivo (bloqueo)
  const [deporte, setDeporte] = useState('FUTBOL')
  // El precio arranca con la tarifa de la cancha y se puede cambiar (descuento, evento). Mientras no se toque, sigue a la tarifa.
  const [precioEscrito, setPrecioEscrito] = useState('')
  const [precioTocado, setPrecioTocado] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const dialogo = ref.current
    if (dialogo && !dialogo.open) dialogo.showModal()
  }, [])

  function cambiarSede(id) {
    const nueva = sedes.find((s) => s.id === Number(id))
    setSedeId(nueva.id)
    setCanchaId(nueva.canchas[0]?.id)
    setHora(nueva.horaApertura)
    setDuracion(1)
  }

  const horas = Array.from({ length: sede.horaCierre - sede.horaApertura }, (_, i) => sede.horaApertura + i)
  const maxDuracion = Math.min(12, sede.horaCierre - hora)
  const cancha = sede.canchas.find((c) => c.id === Number(canchaId))
  const evento = deporte === 'EVENTO'
  const tarifa = cancha ? tarifaTotal(cancha, sede, hora, duracion) : 0
  // Un evento no tiene tarifa: el precio se acuerda y se escribe.
  const precioMostrado = precioTocado ? precioEscrito : evento ? '' : String(tarifa)

  async function enviar(e) {
    e.preventDefault()
    setEnviando(true)
    setError('')
    try {
      const base = { canchaId: Number(canchaId), fecha, hora: Number(hora), duracion: Number(duracion) }
      if (bloqueo) await bloquearHoras({ ...base, motivo: texto.trim() })
      else {
        await crearReservaManual({
          ...base, nombre: nombre.trim(), telefono: telefono || undefined,
          email: email.trim() || undefined, notas: texto.trim() || undefined, deporte,
          precio: precioTocado || evento ? Number(precioMostrado) : undefined,
        })
      }
      onGuardado()
    } catch (err) {
      setError(err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <dialog ref={ref} className="modal" aria-labelledby="form-titulo" onClose={onCerrar}
      onClick={(e) => e.target === ref.current && onCerrar()}>
      <form onSubmit={enviar} className="modal-cuerpo">
        <h2 id="form-titulo">{bloqueo ? 'Bloquear horas' : 'Nueva reserva manual'}</h2>

        <label className="campo" htmlFor="f-sede">
          <span>Sede</span>
          <select id="f-sede" value={sede.id} onChange={(e) => cambiarSede(e.target.value)}>
            {sedes.map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
          </select>
        </label>
        <label className="campo" htmlFor="f-cancha">
          <span>Cancha</span>
          <select id="f-cancha" value={canchaId} onChange={(e) => setCanchaId(e.target.value)}>
            {sede.canchas.map((c) => <option key={c.id} value={c.id}>{c.nombre} ({c.tipoEtiqueta})</option>)}
          </select>
        </label>
        <div className="campos-fila">
          <label className="campo" htmlFor="f-fecha">
            <span>Día</span>
            <input id="f-fecha" type="date" value={fecha} min={hoyEnLima()} required
              onChange={(e) => setFecha(e.target.value)} />
          </label>
          <label className="campo" htmlFor="f-hora">
            <span>Desde</span>
            <select id="f-hora" value={hora} onChange={(e) => { setHora(Number(e.target.value)); setDuracion(1) }}>
              {horas.map((h) => <option key={h} value={h}>{formatoHora(h)}</option>)}
            </select>
          </label>
          <label className="campo" htmlFor="f-duracion">
            <span>Horas</span>
            <select id="f-duracion" value={duracion} onChange={(e) => setDuracion(Number(e.target.value))}>
              {Array.from({ length: maxDuracion }, (_, i) => i + 1).map((n) => <option key={n} value={n}>{n}</option>)}
            </select>
          </label>
        </div>

        {bloqueo ? (
          <label className="campo" htmlFor="f-motivo">
            <span>Motivo *</span>
            <input id="f-motivo" value={texto} onChange={(e) => setTexto(e.target.value)} required maxLength={200}
              placeholder="Mantenimiento del césped, torneo…" />
          </label>
        ) : (
          <>
            <label className="campo" htmlFor="f-nombre">
              <span>Nombre del cliente *</span>
              <input id="f-nombre" value={nombre} onChange={(e) => setNombre(e.target.value)} required maxLength={120} />
            </label>
            <div className="campos-fila">
              <label className="campo" htmlFor="f-tel">
                <span>Teléfono <small>(opcional)</small></span>
                <input id="f-tel" type="tel" inputMode="numeric" value={telefono} pattern="\d{9}"
                  title="9 dígitos, sin espacios" onChange={(e) => setTelefono(e.target.value.replace(/\D/g, '').slice(0, 9))} />
              </label>
              <label className="campo" htmlFor="f-email">
                <span>Correo <small>(opcional)</small></span>
                <input id="f-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} maxLength={160} />
              </label>
            </div>
            <label className="campo" htmlFor="f-deporte">
              <span>Deporte</span>
              <select id="f-deporte" value={deporte}
                onChange={(e) => { setDeporte(e.target.value); setPrecioTocado(false); setPrecioEscrito('') }}>
                {DEPORTES_ADMIN.map((d) => <option key={d.valor} value={d.valor}>{d.etiqueta}</option>)}
              </select>
            </label>
            <label className="campo" htmlFor="f-precio">
              <span>Precio total (S/){evento && ' *'}</span>
              <input id="f-precio" type="number" inputMode="decimal" min="0" max="999999" step="0.01"
                value={precioMostrado} required={evento}
                onChange={(e) => { setPrecioEscrito(e.target.value); setPrecioTocado(true) }} />
              <small className="suave">
                {evento
                  ? 'Escribe el precio acordado para el evento.'
                  : `Tarifa de la cancha: ${soles(tarifa)}. Cámbialo si hay un descuento o un acuerdo.`}
              </small>
            </label>
            <label className="campo" htmlFor="f-notas">
              <span>Notas (opcional)</span>
              <input id="f-notas" value={texto} onChange={(e) => setTexto(e.target.value)} maxLength={300} />
            </label>
          </>
        )}

        {error && <p className="error" role="alert">{error}</p>}
        <div className="acciones modal-acciones">
          <button type="button" className="boton secundario" onClick={onCerrar}>Cancelar</button>
          <button type="submit" className="boton" disabled={enviando}>
            {enviando ? 'Guardando…' : bloqueo ? 'Bloquear' : 'Guardar reserva'}
          </button>
        </div>
      </form>
    </dialog>
  )
}
