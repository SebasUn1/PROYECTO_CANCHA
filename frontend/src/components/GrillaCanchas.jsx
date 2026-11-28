import { estaElegida } from '../utils/seleccion'
import { formatoHora, soles } from '../utils/fechas'

/**
 * La grilla del día: una columna por cancha y una fila por hora, con el precio en cada
 * celda. Verde = disponible (se toca), rosado = ocupado, vacío = ya pasó. En el
 * encabezado de cada cancha dice cuántas horas libres le quedan ese día.
 */
export default function GrillaCanchas({ sede, datos, seleccion, onToque }) {
  const turnosPorCancha = new Map(
    datos.canchas.map((c) => [c.canchaId, new Map(c.horas.map((t) => [t.hora, t]))]),
  )
  const libres = (canchaId) =>
    [...(turnosPorCancha.get(canchaId)?.values() ?? [])].filter((t) => t.estado === 'LIBRE').length

  // Si es hoy, las horas que ya pasaron en todas las canchas no aportan: no se dibujan.
  const horas = Array.from({ length: sede.horaCierre - sede.horaApertura }, (_, i) => sede.horaApertura + i)
    .filter((h) => sede.canchas.some((c) => turnosPorCancha.get(c.id)?.get(h)?.estado !== 'PASADA'))

  if (horas.length === 0) {
    return <p className="nota">Ya no quedan horarios para este día. Prueba con otro día.</p>
  }

  return (
    <div className="grilla-marco">
      <table className="grilla" style={{ '--columnas': sede.canchas.length }}>
        <caption className="solo-lectores">Horarios de {sede.nombre} para el día elegido</caption>
        <thead>
          <tr>
            <th scope="col" className="grilla-hora">Hora</th>
            {sede.canchas.map((c) => (
              <th scope="col" key={c.id}>
                <span className="grilla-cancha">{c.nombre}</span>
                <small>{c.tipoEtiqueta}{c.techada && ' · techada'}</small>
                <span className={libres(c.id) === 0 ? 'pastilla agotada' : 'pastilla'}>{libres(c.id)}h libres</span>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {horas.map((hora) => (
            <tr key={hora}>
              <th scope="row" className="grilla-hora"><span>{formatoHora(hora)}</span></th>
              {sede.canchas.map((c) => {
                const turno = turnosPorCancha.get(c.id)?.get(hora)
                if (!turno || turno.estado === 'PASADA') {
                  return <td key={c.id}><span className="celda pasada" aria-hidden="true" /></td>
                }
                if (turno.estado === 'OCUPADA') {
                  return (
                    <td key={c.id}>
                      <span className="celda ocupada">
                        {soles(turno.precio)}<span className="solo-lectores"> ocupado</span>
                      </span>
                    </td>
                  )
                }
                const elegida = estaElegida(seleccion, c.id, hora)
                return (
                  <td key={c.id}>
                    <button
                      type="button"
                      className="celda libre"
                      aria-pressed={elegida}
                      aria-label={`${c.nombre}, ${formatoHora(hora)}, disponible, ${soles(turno.precio)}`}
                      onClick={() => onToque(c.id, hora)}
                    >
                      {soles(turno.precio)}
                    </button>
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
