import { Link } from 'react-router-dom'
import { fechaCorta, formatoHora, sumarDias } from '../utils/fechas'

const MAX_HORAS = 5

/** Por sede: las horas de hoy en las que queda al menos una cancha libre, con cuántas. */
function horasLibres(disponibilidad) {
  const libresPorHora = new Map()
  for (const cancha of disponibilidad.canchas) {
    for (const turno of cancha.horas) {
      if (turno.estado === 'LIBRE') libresPorHora.set(turno.hora, (libresPorHora.get(turno.hora) ?? 0) + 1)
    }
  }
  return [...libresPorHora.entries()].sort((a, b) => a[0] - b[0])
}

/**
 * El tablero de la portada: lo primero que se ve es lo que le sirve a quien quiere
 * jugar hoy, las horas que siguen libres en cada sede. Cada hora lleva directo a esa
 * cancha en la grilla de la sede.
 */
export default function PizarraHoy({ sedes, disponibilidades, hoy }) {
  return (
    <section className="pizarra" aria-labelledby="pizarra-titulo">
      <header>
        <h2 id="pizarra-titulo">Libres hoy</h2>
        <span>{fechaCorta(hoy)}</span>
      </header>
      <ul>
        {sedes.map((sede, i) => {
          const libres = horasLibres(disponibilidades[i])
          const visibles = libres.slice(0, MAX_HORAS)
          const resto = libres.length - visibles.length
          return (
            <li key={sede.slug} style={{ '--i': i }}>
              <Link to={`/sedes/${sede.slug}`} className="pizarra-sede">
                {sede.distrito}
              </Link>
              {visibles.length === 0 ? (
                <Link to={`/sedes/${sede.slug}?fecha=${sumarDias(hoy, 1)}`} className="pizarra-vacia">
                  Sin turnos libres hoy. Ver mañana
                </Link>
              ) : (
                <div className="pizarra-horas">
                  {visibles.map(([hora, cuantas], j) => (
                    <Link
                      key={hora}
                      to={`/sedes/${sede.slug}?fecha=${hoy}&hora=${hora}`}
                      className={j === 0 ? 'hora-pill proxima' : 'hora-pill'}
                      title={`${cuantas} ${cuantas === 1 ? 'cancha libre' : 'canchas libres'}`}
                    >
                      {formatoHora(hora)}
                    </Link>
                  ))}
                  {resto > 0 && (
                    <Link to={`/sedes/${sede.slug}?fecha=${hoy}`} className="pizarra-mas">
                      +{resto} más
                    </Link>
                  )}
                </div>
              )}
            </li>
          )
        })}
      </ul>
    </section>
  )
}
