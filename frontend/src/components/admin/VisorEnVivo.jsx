import { rangoHora } from '../../utils/fechas'
import { duracionLegible, visorDeCancha } from '../../utils/enVivo'

/** Una línea del visor: horario, quién y, si hay teléfono, cómo llamarlo. */
function Turno({ turno, detalle }) {
  const { r } = turno
  const bloqueo = r.tipo === 'BLOQUEO'
  return (
    <>
      <strong>{bloqueo ? `Bloqueada: ${r.notas}` : r.cliente}</strong>
      <small className="bloque suave">
        {rangoHora(r.hora, r.duracion)}{detalle && ` · ${detalle}`}
        {r.estado === 'PENDIENTE' && ' · por pagar'}
      </small>
      {r.clienteTelefono && <a className="bloque" href={`tel:${r.clienteTelefono}`}>{r.clienteTelefono}</a>}
    </>
  )
}

/**
 * Visor en vivo de una cancha: quién juega ahora, quién jugó justo antes y quién sigue.
 * `minutos` son los minutos desde medianoche en Lima; la página los actualiza cada medio minuto.
 */
export default function VisorEnVivo({ filas, minutos }) {
  const { ahora, anterior, siguiente } = visorDeCancha(filas, minutos)
  return (
    <aside className="visor" aria-label="En vivo">
      <h4 className="visor-titulo"><span className="punto-vivo" aria-hidden="true" /> En vivo</h4>

      <div className={ahora ? 'visor-bloque jugando' : 'visor-bloque'}>
        <span className="visor-etiqueta">Jugando ahora</span>
        {ahora
          ? <Turno turno={ahora} detalle={`termina en ${duracionLegible(ahora.fin - minutos)}`} />
          : <span className="suave">Libre en este momento</span>}
      </div>

      <div className="visor-bloque">
        <span className="visor-etiqueta">Jugó antes</span>
        {anterior
          ? <Turno turno={anterior} detalle={`terminó hace ${duracionLegible(minutos - anterior.fin)}`} />
          : <span className="suave">Nadie todavía</span>}
      </div>

      <div className="visor-bloque">
        <span className="visor-etiqueta">Juega después</span>
        {siguiente
          ? <Turno turno={siguiente} detalle={`empieza en ${duracionLegible(siguiente.inicio - minutos)}`} />
          : <span className="suave">Sin más reservas hoy</span>}
      </div>
    </aside>
  )
}
