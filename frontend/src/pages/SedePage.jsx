import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { crearReserva } from '../api/reservas'
import { disponibilidad, obtenerSede } from '../api/sedes'
import EstadoCarga from '../components/EstadoCarga'
import FotoSede from '../components/FotoSede'
import GrillaCanchas from '../components/GrillaCanchas'
import ModalReserva from '../components/ModalReserva'
import { useCarga } from '../hooks/useCarga'
import { formatoHora, hoyEnLima, rangoHora, soles, sumarDias } from '../utils/fechas'
import { alternarSeleccion } from '../utils/seleccion'

/** Hasta cuántos días adelante se puede reservar (igual que el backend). */
const DIAS_ADELANTE = 30

/**
 * Página de una sede: el día arriba, la grilla de canchas por horas en medio y, al tocar
 * celdas libres, una barra inferior con lo elegido y el botón "Reservar". No hace falta cuenta.
 */
export default function SedePage() {
  const { slug } = useParams()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()

  const hoy = hoyEnLima()
  const ultimo = sumarDias(hoy, DIAS_ADELANTE)
  const pedida = params.get('fecha')
  const fecha = pedida && pedida >= hoy && pedida <= ultimo ? pedida : hoy

  const sedeCarga = useCarga(() => obtenerSede(slug), [slug])
  const grilla = useCarga(() => disponibilidad(slug, fecha), [slug, fecha])

  const [seleccion, setSeleccion] = useState(null)
  const [formulario, setFormulario] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')
  const sede = sedeCarga.datos

  // Con ?hora= (desde la pizarra de la portada) la persona viene por un turno concreto: se
  // deja elegido, una sola vez. Después manda lo que toque.
  const preseleccionado = useRef(false)
  useEffect(() => {
    if (preseleccionado.current || !grilla.datos || !sede) return
    preseleccionado.current = true
    const pedidaHora = params.get('hora')
    if (pedidaHora === null) return
    const hora = Number(pedidaHora)
    const libre = (c) => c.horas.some((t) => t.hora === hora && t.estado === 'LIBRE')
    const preferida = Number(params.get('cancha'))
    const elegida = grilla.datos.canchas.find((c) => c.canchaId === preferida && libre(c))
      ?? grilla.datos.canchas.find(libre)
    if (elegida) setSeleccion({ canchaId: elegida.canchaId, inicio: hora, duracion: 1 })
    // Solo cuando llegan los primeros datos.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [grilla.datos, sede])

  const precios = useMemo(() => {
    const deCancha = grilla.datos?.canchas.find((c) => c.canchaId === seleccion?.canchaId)
    return new Map((deCancha?.horas ?? []).map((t) => [t.hora, Number(t.precio)]))
  }, [grilla.datos, seleccion?.canchaId])

  if (!sede) {
    return (
      <div className="contenedor seccion">
        <EstadoCarga cargando={sedeCarga.cargando} error={sedeCarga.error} onReintentar={sedeCarga.recargar} />
        {sedeCarga.error && <Link to="/">Volver al inicio</Link>}
      </div>
    )
  }

  const cancha = seleccion && sede.canchas.find((c) => c.id === seleccion.canchaId)
  const total = seleccion
    ? Array.from({ length: seleccion.duracion }, (_, i) => precios.get(seleccion.inicio + i) ?? 0)
      .reduce((suma, p) => suma + p, 0)
    : 0

  function irAlDia(nueva) {
    setSeleccion(null)
    setError('')
    setParams({ fecha: nueva }, { replace: true })
  }

  async function confirmar(datos) {
    setEnviando(true)
    setError('')
    try {
      const reserva = await crearReserva({
        canchaId: seleccion.canchaId, fecha, hora: seleccion.inicio, duracion: seleccion.duracion, ...datos,
      })
      navigate(`/reserva/${reserva.codigo}`, { state: { nueva: true } })
    } catch (err) {
      setError(err.message)
      // Otra persona pudo tomar el horario: se vuelve a pedir la grilla para mostrarlo.
      grilla.recargar()
    } finally {
      setEnviando(false)
    }
  }

  const cierre = sede.horaCierre === 24 ? 'medianoche' : formatoHora(sede.horaCierre)

  return (
    <>
      <section className="sede-encabezado">
        <div className="contenedor">
          <Link to="/" className="volver">Todas las sedes</Link>
          <h1 className="sede-titulo">{sede.nombre}</h1>
          <p className="sede-direccion">
            <span aria-hidden="true">📍</span> {sede.direccion}, {sede.distrito}
          </p>
          <ul className="etiquetas centradas">
            {sede.servicios.map((s) => <li key={s}>{s}</li>)}
            <li>Atención {formatoHora(sede.horaApertura)} a {cierre}</li>
          </ul>
          <div className="acciones centradas">
            {sede.telefono && (
              <a className="boton secundario" href={`tel:${sede.telefono.replace(/\s/g, '')}`}>Llamar al local</a>
            )}
            <a className="boton secundario" target="_blank" rel="noreferrer"
              href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${sede.direccion}, ${sede.distrito}, Lima`)}`}>
              Cómo llegar
            </a>
          </div>
          <FotoSede sede={sede} tipo={sede.canchas[0]?.tipo} className="foto-ancha" />
        </div>
      </section>

      <section className="seccion reserva" id="horarios">
        <div className="contenedor">
          <div className="fecha-nav">
            <button type="button" className="redondo" aria-label="Día anterior"
              disabled={fecha <= hoy} onClick={() => irAlDia(sumarDias(fecha, -1))}>‹</button>
            <input type="date" value={fecha} min={hoy} max={ultimo} aria-label="Fecha"
              onChange={(e) => e.target.value && irAlDia(e.target.value)} />
            <button type="button" className="redondo" aria-label="Día siguiente"
              disabled={fecha >= ultimo} onClick={() => irAlDia(sumarDias(fecha, 1))}>›</button>
            {fecha !== hoy && <button type="button" className="hoy" onClick={() => irAlDia(hoy)}>Hoy</button>}
            {fecha === hoy && <span className="hoy activo">Hoy</span>}
          </div>

          <ul className="leyenda-horas" aria-label="Significado de los colores">
            <li><span className="muestra libre" /> Disponible</li>
            <li><span className="muestra ocupada" /> Ocupado</li>
            <li><span className="muestra elegida" /> Seleccionado</li>
          </ul>

          {grilla.datos
            ? <GrillaCanchas sede={sede} datos={grilla.datos} seleccion={seleccion}
                onToque={(canchaId, hora) => { setError(''); setSeleccion((s) => alternarSeleccion(s, canchaId, hora)) }} />
            : <EstadoCarga cargando={grilla.cargando} error={grilla.error} onReintentar={grilla.recargar}
                textoCarga="Cargando horarios…" />}

          <p className="nota leyenda">
            Toca una hora libre; toca las horas siguientes para reservar hasta 3 seguidas. Precios por hora (desde las{' '}
            {formatoHora(sede.horaNoche)} rige la tarifa de noche). El pago se hace en el local.
          </p>
        </div>
      </section>

      {seleccion && cancha && (
        <div className="barra-reserva" role="region" aria-label="Tu selección">
          <div className="contenedor barra-dentro">
            <strong className="barra-cancha">{cancha.nombre} - {cancha.tipo}</strong>
            <span className="barra-horas">{rangoHora(seleccion.inicio, seleccion.duracion)}</span>
            <span className="barra-duracion">{seleccion.duracion} {seleccion.duracion === 1 ? 'hora' : 'horas'}</span>
            <span className="barra-precio">{soles(total)}</span>
            <button type="button" className="cerrar" aria-label="Quitar selección"
              onClick={() => setSeleccion(null)}>✕</button>
            <button type="button" className="boton" onClick={() => { setError(''); setFormulario(true) }}>
              ✓ Reservar
            </button>
          </div>
        </div>
      )}

      {formulario && seleccion && cancha && (
        <ModalReserva
          sede={sede} cancha={cancha} fecha={fecha} inicio={seleccion.inicio} duracion={seleccion.duracion}
          total={total} enviando={enviando} error={error} onConfirmar={confirmar}
          onCerrar={() => { setFormulario(false); setError('') }}
        />
      )}
    </>
  )
}
