import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { crearReserva } from '../api/reservas'
import { disponibilidad, obtenerSede } from '../api/sedes'
import { useAuth } from '../auth/AuthContext'
import EstadoCarga from '../components/EstadoCarga'
import GrillaHoras from '../components/GrillaHoras'
import SelectorDia from '../components/SelectorDia'
import { enlaceWhatsapp } from '../config/marca'
import { useCarga } from '../hooks/useCarga'
import { diasDesde, fechaCorta, formatoHora, hoyEnLima, rangoHora, soles } from '../utils/fechas'

const DIAS_VISIBLES = 14

export default function SedePage() {
  const { slug } = useParams()
  const [params, setParams] = useSearchParams()
  const { session } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const hoy = hoyEnLima()
  const dias = useMemo(() => diasDesde(hoy, DIAS_VISIBLES), [hoy])
  const pedida = params.get('fecha')
  const fecha = dias.includes(pedida) ? pedida : hoy

  const sedeCarga = useCarga(() => obtenerSede(slug), [slug])
  const grilla = useCarga(() => disponibilidad(slug, fecha), [slug, fecha])

  const [seleccion, setSeleccion] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')
  const [confirmada, setConfirmada] = useState(null)

  // Si llegan con ?hora= (desde la pizarra de la portada o al volver de iniciar sesión),
  // se deja ese turno ya elegido, una sola vez: después manda lo que toque la persona.
  const preseleccionado = useRef(false)
  // Con ?hora= la persona viene por un turno concreto: se la lleva a esa celda (o a la
  // grilla, si ya no está libre) en vez de dejarla leyendo la cabecera de la sede.
  const scrollPendiente = useRef(null)
  useEffect(() => {
    if (preseleccionado.current || !grilla.datos) return
    preseleccionado.current = true
    const hora = Number(params.get('hora'))
    if (!params.get('hora') || Number.isNaN(hora)) return
    scrollPendiente.current = 'seccion'
    const canchaPedida = Number(params.get('cancha'))
    const libre = (c) => c.horas.some((t) => t.hora === hora && t.estado === 'LIBRE')
    const cancha = grilla.datos.canchas.find((c) => c.canchaId === canchaPedida && libre(c))
      ?? grilla.datos.canchas.find(libre)
    if (cancha) {
      setSeleccion({ canchaId: cancha.canchaId, hora })
      scrollPendiente.current = 'celda'
    }
    // Solo cuando llegan los primeros datos.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [grilla.datos])

  const sede = sedeCarga.datos

  // Corre cuando ya está dibujada la grilla con el turno elegido.
  useEffect(() => {
    if (!scrollPendiente.current || !sede || !grilla.datos) return
    const aLaCelda = scrollPendiente.current === 'celda'
    const destino = aLaCelda
      ? document.querySelector('.turno.libre[aria-pressed="true"]')
      : document.getElementById('horarios')
    if (!destino) return
    scrollPendiente.current = null
    destino.scrollIntoView({ behavior: 'smooth', block: aLaCelda ? 'center' : 'start' })
  }, [sede, grilla.datos, seleccion])

  // La confirmación aparece arriba de la grilla: sin esto quedaba fuera de pantalla.
  useEffect(() => {
    if (confirmada) document.getElementById('confirmacion')?.scrollIntoView({ behavior: 'smooth', block: 'center' })
  }, [confirmada])

  if (!sede) {
    return (
      <div className="contenedor seccion">
        <EstadoCarga cargando={sedeCarga.cargando} error={sedeCarga.error} onReintentar={sedeCarga.recargar} />
        {sedeCarga.error && <Link to="/">Volver al inicio</Link>}
      </div>
    )
  }

  const cancha = seleccion && sede.canchas.find((c) => c.id === seleccion.canchaId)
  const turno = seleccion && grilla.datos?.canchas
    .find((c) => c.canchaId === seleccion.canchaId)?.horas.find((t) => t.hora === seleccion.hora)
  const cierre = sede.horaCierre === 24 ? 'medianoche' : formatoHora(sede.horaCierre)

  function cambiarDia(nueva) {
    setSeleccion(null)
    setError('')
    setParams({ fecha: nueva }, { replace: true })
  }

  async function reservar() {
    if (!session) {
      // Después de ingresar vuelve a esta misma pantalla con el turno ya elegido.
      const vuelta = `${location.pathname}?fecha=${fecha}&hora=${seleccion.hora}&cancha=${seleccion.canchaId}`
      navigate('/login', { state: { from: vuelta } })
      return
    }
    setEnviando(true)
    setError('')
    try {
      setConfirmada(await crearReserva({ canchaId: seleccion.canchaId, fecha, hora: seleccion.hora }))
      setSeleccion(null)
    } catch (err) {
      setError(err.message)
      setSeleccion(null)
    } finally {
      setEnviando(false)
      // Haya salido bien o no, la grilla se vuelve a pedir: otra persona pudo tomar turnos.
      grilla.recargar()
    }
  }

  return (
    <>
      <section className="sede-cabecera con-banda">
        <div className="contenedor">
          <Link to="/" className="volver">Todas las sedes</Link>
          <h1 className="sede-titulo">{sede.distrito}</h1>
          <p className="sede-nombre">{sede.nombre}</p>
          <div className="sede-datos">
            <p>{sede.direccion}</p>
            {sede.referencia && <p className="suave">{sede.referencia}</p>}
            <p>Atención de {formatoHora(sede.horaApertura)} a {cierre}</p>
          </div>
          {sede.descripcion && <p className="sede-descripcion">{sede.descripcion}</p>}
          <ul className="etiquetas">
            {sede.servicios.map((s) => <li key={s}>{s}</li>)}
          </ul>
          <div className="acciones">
            {sede.telefono && (
              <a className="boton secundario" href={`tel:${sede.telefono.replace(/\s/g, '')}`}>Llamar</a>
            )}
            <a className="boton secundario" target="_blank" rel="noreferrer"
              href={enlaceWhatsapp(`Hola, quiero consultar por una cancha en ${sede.nombre}`)}>
              WhatsApp
            </a>
            <a className="boton secundario" target="_blank" rel="noreferrer"
              href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${sede.direccion}, ${sede.distrito}, Lima`)}`}>
              Cómo llegar
            </a>
          </div>
        </div>
      </section>

      <section className="seccion reserva" id="horarios">
        <div className="contenedor">
          <h2>Elige día y horario</h2>
          <SelectorDia dias={dias} hoy={hoy} valor={fecha} onCambio={cambiarDia} />

          {confirmada && (
            <div className="confirmacion" id="confirmacion" role="status">
              <h3>Reserva confirmada</h3>
              <p>
                {confirmada.canchaNombre} ({confirmada.canchaTipo}) en {confirmada.distrito}.{' '}
                {fechaCorta(confirmada.fecha)}, {rangoHora(confirmada.hora)}.
              </p>
              <p>Pagas {soles(confirmada.precio)} en el local. Puedes cancelar hasta 2 horas antes.</p>
              <div className="acciones">
                <Link className="boton" to="/mis-reservas">Ver mis reservas</Link>
                <button type="button" className="boton secundario" onClick={() => setConfirmada(null)}>
                  Reservar otro horario
                </button>
              </div>
            </div>
          )}
          {error && <p className="error" role="alert">{error}</p>}

          {grilla.datos
            ? <GrillaHoras sede={sede} datos={grilla.datos} seleccion={seleccion} onElegir={setSeleccion} />
            : <EstadoCarga cargando={grilla.cargando} error={grilla.error} onReintentar={grilla.recargar}
                textoCarga="Cargando horarios…" />}

          <p className="nota leyenda">
            Los precios son por hora. Desde las {formatoHora(sede.horaNoche)} rige la tarifa de noche. El pago
            se hace en el local.
          </p>
        </div>
      </section>

      {seleccion && cancha && turno && (
        <div className="barra-reserva" role="region" aria-label="Tu reserva">
          <div className="contenedor barra-dentro">
            <p>
              <strong>{cancha.nombre} ({cancha.tipoEtiqueta})</strong>
              <span>{fechaCorta(fecha)}, {rangoHora(seleccion.hora)}</span>
            </p>
            <p className="barra-precio">{soles(turno.precio)}</p>
            <button type="button" className="boton" onClick={reservar} disabled={enviando}>
              {enviando ? 'Reservando…' : session ? 'Reservar este horario' : 'Ingresar para reservar'}
            </button>
          </div>
        </div>
      )}
    </>
  )
}
