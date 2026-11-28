import { formatoHora, soles } from '../utils/fechas'

/**
 * La grilla de turnos de un día: una fila por hora y una columna por cancha, como la
 * pizarra de turnos que cuelga en la puerta de la cancha. Cada celda dice si ese
 * turno está libre (se puede tocar), ocupado o ya pasó.
 */
export default function GrillaHoras({ sede, datos, seleccion, onElegir }) {
  const turnosPorCancha = new Map(
    datos.canchas.map((c) => [c.canchaId, new Map(c.horas.map((t) => [t.hora, t]))]),
  )
  const horas = Array.from(
    { length: sede.horaCierre - sede.horaApertura },
    (_, i) => sede.horaApertura + i,
  )

  return (
    <div className="grilla-marco">
      <table className="grilla" style={{ '--columnas': sede.canchas.length }}>
        <caption className="solo-lectores">Horarios de {sede.distrito} para el día elegido</caption>
        <thead>
          <tr>
            <th scope="col">Hora</th>
            {sede.canchas.map((c) => (
              <th scope="col" key={c.id}>
                {c.nombre}
                <small>
                  {c.tipoEtiqueta}
                  {c.techada && ', techada'}
                </small>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {horas.map((hora) => (
            <tr key={hora} className={hora >= sede.horaNoche ? 'noche' : undefined}>
              <th scope="row">{formatoHora(hora)}</th>
              {sede.canchas.map((c) => {
                const turno = turnosPorCancha.get(c.id)?.get(hora)
                if (!turno || turno.estado === 'PASADA') {
                  return (
                    <td key={c.id}>
                      <span className="turno pasada" />
                    </td>
                  )
                }
                if (turno.estado === 'OCUPADA') {
                  return (
                    <td key={c.id}>
                      <span className="turno ocupada">Ocupada</span>
                    </td>
                  )
                }
                const elegido = seleccion?.canchaId === c.id && seleccion?.hora === hora
                return (
                  <td key={c.id}>
                    <button
                      type="button"
                      className="turno libre"
                      aria-pressed={elegido}
                      aria-label={`${c.nombre}, ${formatoHora(hora)}, libre, ${soles(turno.precio)}`}
                      onClick={() => onElegir({ canchaId: c.id, hora })}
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
