import { partesDeDia } from '../utils/fechas'

/** Tira de días para elegir la fecha. El de hoy y el de mañana dicen su nombre. */
export default function SelectorDia({ dias, hoy, valor, onCambio }) {
  return (
    <div className="dias" role="group" aria-label="Día">
      {dias.map((fecha) => {
        const { diaSemana, numero, mes, relativo } = partesDeDia(fecha, hoy)
        return (
          <button
            key={fecha}
            type="button"
            className="dia"
            aria-pressed={fecha === valor}
            onClick={() => onCambio(fecha)}
          >
            <small>{relativo ?? diaSemana}</small>
            <strong>{numero}</strong>
            <small>{mes}</small>
          </button>
        )
      })}
    </div>
  )
}
