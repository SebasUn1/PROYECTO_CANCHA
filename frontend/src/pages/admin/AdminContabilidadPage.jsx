import { useState } from 'react'
import { contabilidadDelMes } from '../../api/admin'
import EstadoCarga from '../../components/EstadoCarga'
import { useCarga } from '../../hooks/useCarga'
import { hoyEnLima, soles } from '../../utils/fechas'

const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre']

/** "2026-12" → "diciembre de 2026" */
function nombreDelMes(mes) {
  const [anio, numero] = mes.split('-')
  return `${MESES[Number(numero) - 1]} de ${anio}`
}

/** Mes anterior o siguiente de un "AAAA-MM". */
function moverMes(mes, delta) {
  const [anio, numero] = mes.split('-').map(Number)
  const total = anio * 12 + (numero - 1) + delta
  return `${Math.floor(total / 12)}-${String((total % 12) + 1).padStart(2, '0')}`
}

/**
 * Cuánto ganó el local en un mes, por fútbol, vóley y eventos. Solo suma lo confirmado como
 * pagado; lo que aún espera pago se muestra aparte porque puede vencer y no cobrarse.
 */
export default function AdminContabilidadPage() {
  const [mes, setMes] = useState(hoyEnLima().slice(0, 7))
  const datos = useCarga(() => contabilidadDelMes(mes), [mes])
  const c = datos.datos

  return (
    <div className="contenedor seccion">
      <h1>Contabilidad</h1>
      <div className="agenda-controles">
        <button type="button" className="boton secundario" onClick={() => setMes(moverMes(mes, -1))}>‹ Mes anterior</button>
        <input type="month" value={mes} onChange={(e) => e.target.value && setMes(e.target.value)} aria-label="Mes" />
        <button type="button" className="boton secundario" onClick={() => setMes(moverMes(mes, 1))}>Mes siguiente ›</button>
        <button type="button" className="boton secundario" onClick={() => setMes(hoyEnLima().slice(0, 7))}>Este mes</button>
      </div>

      <EstadoCarga cargando={datos.cargando && !c} error={datos.error} onReintentar={datos.recargar} />
      {c && (
        <>
          <p className="agenda-total">
            <strong>{nombreDelMes(c.mes)}</strong>: {c.reservas} {c.reservas === 1 ? 'reserva pagada' : 'reservas pagadas'}.
          </p>
          <div className="tabla-marco">
            <table className="tabla tabla-contable">
              <thead>
                <tr>
                  <th>Concepto</th>
                  <th className="num">Reservas</th>
                  <th className="num">Horas</th>
                  <th className="num">Ganado</th>
                </tr>
              </thead>
              <tbody>
                {c.lineas.map((l) => (
                  <tr key={l.deporte}>
                    <td>{l.etiqueta}</td>
                    <td className="num">{l.reservas}</td>
                    <td className="num">{l.horas}</td>
                    <td className="num">{soles(l.total)}</td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr>
                  <th>Total del mes</th>
                  <th className="num">{c.reservas}</th>
                  <th className="num">{c.lineas.reduce((suma, l) => suma + l.horas, 0)}</th>
                  <th className="num total-mes">{soles(c.total)}</th>
                </tr>
              </tfoot>
            </table>
          </div>
          <p className="nota">
            Falta cobrar: <strong>{soles(c.porCobrar)}</strong> en {c.reservasPorCobrar}{' '}
            {c.reservasPorCobrar === 1 ? 'reserva por pagar' : 'reservas por pagar'}. No está sumado arriba porque
            aún no confirmaste el pago.
          </p>
          <p className="nota">
            Se cuenta por el día en que se juega, no por el día en que se reservó. Las reservas anuladas, las vencidas y los
            bloqueos no suman.
          </p>
        </>
      )}
    </div>
  )
}
