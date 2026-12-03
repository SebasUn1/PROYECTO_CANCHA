import { Link } from 'react-router-dom'
import { disponibilidad, listarSedes } from '../api/sedes'
import EstadoCarga from '../components/EstadoCarga'
import FotoSede from '../components/FotoSede'
import { IconoBalon, IconoPrecio, IconoReloj, IconoUbicacion } from '../components/Iconos'
import PizarraHoy from '../components/PizarraHoy'
import { enlaceWhatsapp } from '../config/marca'
import { useCarga } from '../hooks/useCarga'
import { formatoHora, hoyEnLima, soles } from '../utils/fechas'

const PASOS = [
  {
    titulo: 'Elige el día',
    texto: 'Mira qué horas siguen libres en la cancha, hoy o en los próximos 30 días.',
  },
  {
    titulo: 'Toca tu horario',
    texto: 'Hasta 3 horas seguidas. Solo dejas tu nombre, correo y teléfono: no hace falta crear cuenta.',
  },
  {
    titulo: 'Paga y juega',
    texto: 'Tienes 2 horas para pagar por Yape o transferencia y mandar el comprobante por WhatsApp. Con tu código puedes cancelar hasta 2 horas antes.',
  },
]

const direccionCompleta = (sede) => `${sede.direccion}, ${sede.distrito}, Lima`
const enlaceMapa = (sede) => `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(direccionCompleta(sede))}`
// Mapa incrustado sin clave de API: Google acepta la dirección en el parámetro q.
const mapaIncrustado = (sede) => `https://www.google.com/maps?q=${encodeURIComponent(direccionCompleta(sede))}&output=embed`

/** Resumen de tarifas de una sede: el precio mínimo de día y de noche entre sus canchas. */
function tarifas(sede) {
  const dia = Math.min(...sede.canchas.map((c) => Number(c.precioDia)))
  const noche = Math.min(...sede.canchas.map((c) => Number(c.precioNoche)))
  return { dia, noche }
}

/** Ficha del local: lo que alguien necesita antes de ir (dónde, a qué hora, cuánto) y cómo reservar. */
function FichaLocal({ sede }) {
  const { dia, noche } = tarifas(sede)
  const cancha = sede.canchas[0]
  const cierre = sede.horaCierre === 24 ? 'medianoche' : formatoHora(sede.horaCierre)
  return (
    <div className="local-grid">
      <div className="local-info">
        <FotoSede sede={sede} tipo={cancha?.tipo} />
        <h3 className="local-nombre">{sede.nombre}</h3>
        <ul className="local-datos">
          <li>
            <IconoUbicacion />
            <span>{sede.direccion}, {sede.distrito}{sede.referencia && <small className="bloque suave">{sede.referencia}</small>}</span>
          </li>
          <li>
            <IconoReloj />
            <span>Atendemos de {formatoHora(sede.horaApertura)} a {cierre}, todos los días</span>
          </li>
          <li>
            <IconoBalon />
            <span>Se alquila para <strong>fútbol y vóley</strong>. Para eventos, escríbenos.</span>
          </li>
          {cancha && (
            <li>
              <IconoPrecio />
              <span>
                {cancha.tipoEtiqueta}{cancha.techada && ', techada'} · {soles(dia)} la hora de día
                <small className="bloque suave">{soles(noche)} desde las {formatoHora(sede.horaNoche)} (luz de noche)</small>
              </span>
            </li>
          )}
        </ul>
        {sede.servicios.length > 0 && (
          <ul className="etiquetas">{sede.servicios.map((s) => <li key={s}>{s}</li>)}</ul>
        )}
        <div className="acciones">
          <Link className="boton" to={`/sedes/${sede.slug}`}>Reservar mi hora</Link>
          <a className="boton secundario" href={enlaceMapa(sede)} target="_blank" rel="noreferrer">Cómo llegar</a>
          <a className="boton secundario" href={enlaceWhatsapp('Hola, quiero consultar por la cancha')} target="_blank" rel="noreferrer">WhatsApp</a>
        </div>
      </div>
      <iframe
        className="local-mapa"
        title={`Mapa: ${sede.nombre}, ${sede.direccion}`}
        src={mapaIncrustado(sede)}
        loading="lazy"
        referrerPolicy="no-referrer-when-downgrade"
        allowFullScreen
      />
    </div>
  )
}

export default function InicioPage() {
  const hoy = hoyEnLima()
  const { datos, error, cargando, recargar } = useCarga(async () => {
    const sedes = await listarSedes()
    const disponibilidades = await Promise.all(sedes.map((s) => disponibilidad(s.slug, hoy)))
    return { sedes, disponibilidades }
  }, [hoy])
  const sede = datos?.sedes[0]

  return (
    <>
      {/* Lo primero que se ve: los eventos no se reservan en la web, así que tienen que encontrarse sin buscar. */}
      <aside className="franja-eventos" aria-label="Eventos">
        <div className="contenedor franja-dentro">
          <p>
            <strong>¿Cumpleaños, torneo o evento de empresa?</strong>{' '}
            Alquila la cancha completa: lo coordinamos contigo.
          </p>
          <a className="boton" href={enlaceWhatsapp('Hola, quiero consultar por un evento en la cancha')} target="_blank" rel="noreferrer">
            Consultar por WhatsApp
          </a>
        </div>
      </aside>

      <section className="hero con-banda">
        <div className="contenedor hero-grid">
          <div>
            <h1>¿Pichanga esta noche?</h1>
            <p className="hero-texto">
              {sede ? <>Reserva tu hora de fútbol o vóley en <strong>{sede.nombre}</strong>, en {sede.distrito}.</> : 'Reserva tu cancha por hora.'}{' '}
              Elige el horario, aparta tu turno y paga por Yape o transferencia.
            </p>
            {sede && (
              <p className="hero-direccion"><IconoUbicacion /> {sede.direccion}, {sede.distrito}</p>
            )}
            <div className="acciones">
              <Link className="boton" to={sede ? `/sedes/${sede.slug}` : '/'}>
                Reservar mi hora
              </Link>
              <a className="boton secundario" href="#como">
                Cómo reservar
              </a>
            </div>
          </div>
          <div>
            {datos ? (
              <PizarraHoy sedes={datos.sedes} disponibilidades={datos.disponibilidades} hoy={hoy} />
            ) : (
              <div className="pizarra pizarra-espera">
                <EstadoCarga
                  cargando={cargando}
                  error={error}
                  onReintentar={recargar}
                  textoCarga="Buscando horas libres…"
                />
              </div>
            )}
          </div>
        </div>
      </section>

      <section className="seccion" id="local">
        <div className="contenedor">
          <h2>Dónde jugar</h2>
          <p className="seccion-intro">Ubicación, horario y tarifas de la cancha. Se alquila por hora para fútbol o vóley.</p>
          {datos && datos.sedes.map((s) => <FichaLocal key={s.slug} sede={s} />)}
          {!datos && <EstadoCarga cargando={cargando} error={error} onReintentar={recargar} />}
        </div>
      </section>

      <section className="seccion" id="eventos">
        <div className="contenedor eventos">
          <div>
            <h2>Eventos y otros usos</h2>
            <p className="seccion-intro">
              Además de fútbol y vóley, el local se puede alquilar para cumpleaños, torneos, actividades de empresa u
              otros eventos. No se reservan en la web: los coordinamos contigo para ver fecha, horario y precio.
            </p>
          </div>
          <a className="boton" href={enlaceWhatsapp('Hola, quiero consultar por un evento en la cancha')} target="_blank" rel="noreferrer">
            Consultar por WhatsApp
          </a>
        </div>
      </section>

      <section className="seccion seccion-blanca" id="como">
        <div className="contenedor">
          <h2>Cómo reservar</h2>
          <ol className="pasos">
            {PASOS.map((paso, i) => (
              <li key={paso.titulo}>
                <span className="paso-numero">{i + 1}</span>
                <h3>{paso.titulo}</h3>
                <p>{paso.texto}</p>
              </li>
            ))}
          </ol>
          <p className="seccion-intro">
            Si no ves el horario que buscas, escríbenos por{' '}
            <a href={enlaceWhatsapp('Hola, quiero consultar por un horario')} target="_blank" rel="noreferrer">WhatsApp</a>.
          </p>
        </div>
      </section>
    </>
  )
}
