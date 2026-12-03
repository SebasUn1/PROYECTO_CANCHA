import { fechaCorta, rangoHora, soles } from '../../utils/fechas'
import { etiquetaDeporte } from '../../utils/deporte'
import { etiquetaEstado, horaLima } from '../../utils/pago'

const TIPOS = { CLIENTE: 'Web', MANUAL: 'Manual', BLOQUEO: 'Bloqueo' }

/**
 * Tabla de reservas del panel. Una fila por reserva (no por hora). Un bloqueo muestra su
 * motivo en vez de un cliente. Lo que espera pago se confirma con "Confirmar pago" (cuando
 * ya viste el comprobante); se puede cancelar lo vigente que no ha empezado.
 * `ocultarCancha` quita esa columna cuando la tabla ya está dentro de la sección de una cancha.
 */
export default function TablaReservas({ filas, mostrarFecha = false, ocultarCancha = false, onCancelar, onConfirmar, onEditar }) {
  return (
    <div className="tabla-marco">
      <table className="tabla">
        <thead>
          <tr>
            {mostrarFecha && <th>Fecha</th>}
            <th>Hora</th>
            {!ocultarCancha && <th>Cancha</th>}
            <th>Tipo</th>
            <th>Cliente / motivo</th>
            <th>Teléfono</th>
            <th>Código</th>
            <th>Precio</th>
            <th>Estado</th>
            <th><span className="solo-lectores">Acciones</span></th>
          </tr>
        </thead>
        <tbody>
          {filas.map((r) => {
            const bloqueo = r.tipo === 'BLOQUEO'
            const apagada = r.estado === 'CANCELADA' || r.estado === 'EXPIRADA'
            const porPagar = r.estado === 'PENDIENTE'
            return (
              <tr key={r.id} className={apagada ? 'fila-cancelada' : bloqueo ? 'fila-bloqueo' : porPagar ? 'fila-pendiente' : undefined}>
                {mostrarFecha && <td>{fechaCorta(r.fecha)}</td>}
                <td>{rangoHora(r.hora, r.duracion)}</td>
                {!ocultarCancha && (
                  <td>{r.canchaNombre} ({r.canchaTipo})<small className="bloque suave">{r.sedeNombre}</small></td>
                )}
                <td>
                  <span className={`insignia ${r.tipo.toLowerCase()}`}>{TIPOS[r.tipo]}</span>
                  {!bloqueo && <small className="bloque suave">{etiquetaDeporte(r.deporte)}</small>}
                </td>
                <td>
                  {bloqueo ? r.notas : r.cliente}
                  {!bloqueo && r.clienteEmail && <small className="bloque suave">{r.clienteEmail}</small>}
                  {!bloqueo && r.notas && <small className="bloque suave">“{r.notas}”</small>}
                </td>
                <td>{r.clienteTelefono ? <a href={`tel:${r.clienteTelefono}`}>{r.clienteTelefono}</a> : '—'}</td>
                <td><code>{bloqueo ? '—' : r.codigo}</code></td>
                <td>{bloqueo ? '—' : soles(r.precio)}</td>
                <td>
                  {bloqueo ? '—' : <span className={`insignia estado-${r.estado.toLowerCase()}`}>{etiquetaEstado(r)}</span>}
                  {porPagar && r.venceEn && <small className="bloque suave">hasta las {horaLima(r.venceEn)}</small>}
                </td>
                <td className="acciones-fila">
                  {/* Una vencida aún se puede confirmar si llegó el comprobante tarde y el horario sigue libre. */}
                  {onConfirmar && (porPagar || r.estado === 'EXPIRADA') && !r.pasada && (
                    <button type="button" className="boton pequeno" onClick={() => onConfirmar(r)}>Marcar como pagado</button>
                  )}
                  {/* Se corrige también lo ya jugado: un partido que se alargó o un descuento de último momento. */}
                  {onEditar && !bloqueo && r.estado === 'CONFIRMADA' && (
                    <button type="button" className="boton secundario pequeno" onClick={() => onEditar(r)}>Editar</button>
                  )}
                  {!apagada && !r.pasada && (
                    <button type="button" className="boton secundario pequeno" onClick={() => onCancelar(r)}>
                      {bloqueo ? 'Quitar bloqueo' : 'Anular'}
                    </button>
                  )}
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
