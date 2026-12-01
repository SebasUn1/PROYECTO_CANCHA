import { Link } from 'react-router-dom'
import { disponibilidad, listarSedes } from '../api/sedes'
import FotoSede from '../components/FotoSede'
import EstadoCarga from '../components/EstadoCarga'
import PizarraHoy from '../components/PizarraHoy'
import { MARCA } from '../config/marca'
import { useCarga } from '../hooks/useCarga'
import { hoyEnLima, soles } from '../utils/fechas'

const PASOS = [
  {
    titulo: 'Elige sede y día',
    texto: 'Mira qué horas siguen libres en la sede que te queda más cerca.',
  },
  {
    titulo: 'Toca un horario libre',
    texto: 'Elige tu cancha y hasta 3 horas seguidas. Solo dejas tu nombre, correo y teléfono.',
  },
  {
    titulo: 'Juega y paga en el local',
    texto: 'No pagas nada en la web. Con tu código de reserva puedes cancelar hasta 2 horas antes.',
  },
]

function filaSede(sede) {
  const desde = Math.min(...sede.canchas.map((c) => Number(c.precioDia)))
  const mayor = sede.canchas.find((c) => c.tipo === 'F7') ?? sede.canchas[0]
  const techadas = sede.canchas.filter((c) => c.techada).length
  return { desde, tipo: mayor?.tipo, techadas }
}

export default function InicioPage() {
  const hoy = hoyEnLima()
  const { datos, error, cargando, recargar } = useCarga(async () => {
    const sedes = await listarSedes()
    const disponibilidades = await Promise.all(sedes.map((s) => disponibilidad(s.slug, hoy)))
    return { sedes, disponibilidades }
  }, [hoy])

  return (
    <>
      <section className="hero con-banda">
        <div className="contenedor hero-grid">
          <div>
            <h1>¿Pichanga esta noche?</h1>
            <p className="hero-texto">
              Reserva tu cancha por hora en {datos ? datos.sedes.length : 4} sedes de Lima. Elige el
              horario, aparta tu turno y paga en el local.
            </p>
            <div className="acciones">
              <a className="boton" href="#sedes">
                Ver las sedes
              </a>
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

      <section className="seccion" id="sedes">
        <div className="contenedor">
          <h2>Nuestras sedes</h2>
          <p className="seccion-intro">Una cancha cerca de donde vives, trabajas o te juntas con los amigos.</p>
          {datos && (
            <ul className="sedes-lista">
              {datos.sedes.map((sede) => {
                const { desde, tipo, techadas } = filaSede(sede)
                return (
                  <li key={sede.slug} className="sede-fila">
                    <FotoSede sede={sede} tipo={tipo} />
                    <div>
                      <h3>
                        <Link to={`/sedes/${sede.slug}`}>{sede.distrito}</Link>
                      </h3>
                      <p>{sede.direccion}</p>
                      <p className="suave">
                        {sede.canchas.length} {sede.canchas.length === 1 ? 'cancha' : 'canchas'}
                        {techadas > 0 && `, ${techadas} techada${techadas > 1 ? 's' : ''}`}
                      </p>
                    </div>
                    <div className="sede-accion">
                      <p className="sede-precio">
                        <small>Desde</small> {soles(desde)} <small>la hora</small>
                      </p>
                      <Link className="boton" to={`/sedes/${sede.slug}`}>
                        Ver horarios
                      </Link>
                    </div>
                  </li>
                )
              })}
            </ul>
          )}
          {!datos && <EstadoCarga cargando={cargando} error={error} onReintentar={recargar} />}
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
            ¿Un cumpleaños, un torneo o un partido de la empresa? Escríbenos al WhatsApp {MARCA.whatsappVisible}{' '}
            y lo coordinamos.
          </p>
        </div>
      </section>
    </>
  )
}
