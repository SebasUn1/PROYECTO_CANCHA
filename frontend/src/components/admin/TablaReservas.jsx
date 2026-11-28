import { fechaCorta, rangoHora, soles } from '../../utils/fechas'

const TIPOS = { CLIENTE: 'Web', MANUAL: 'Manual', BLOQUEO: 'Bloqueo' }

/**
 * Tabla de reservas del panel. Una fila por reserva (no por hora). Un bloqueo muestra su
 * motivo en vez de un cliente. Se puede cancelar lo que sigue confirmado y no ha empezado.
 */
export default function TablaReservas({ filas, mostrarFecha = false, onCancelar }) {
  return (
    <div className="tabla-marco">
      <table className="tabla">
        <thead>
          <tr>
            {mostrarFecha && <th>Fecha</th>}
            <th>Hora</th>
            <th>Cancha</th>
            <th>Tipo</th>
            <th>Cliente / motivo</th>
            <th>Teléfono</th>
            <th>Código</th>
            <th>Precio</th>
            {mostrarFecha && <th>Estado</th>}
            <th><span className="solo-lectores">Acciones</span></th>
          </tr>
        </thead>
        <tbody>
          {filas.map((r) => {
            const bloqueo = r.tipo === 'BLOQUEO'
            const cancelada = r.estado === 'CANCELADA'
            return (
              <tr key={r.id} className={cancelada ? 'fila-cancelada' : bloqueo ? 'fila-bloqueo' : undefined}>
                {mostrarFecha && <td>{fechaCorta(r.fecha)}</td>}
                <td>{rangoHora(r.hora, r.duracion)}</td>
                <td>{r.canchaNombre} ({r.canchaTipo})<small className="bloque suave">{r.sedeNombre}</small></td>
                <td><span className={`insignia ${r.tipo.toLowerCase()}`}>{TIPOS[r.tipo]}</span></td>
                <td>
                  {bloqueo ? r.notas : r.cliente}
                  {!bloqueo && r.clienteEmail && <small className="bloque suave">{r.clienteEmail}</small>}
                  {!bloqueo && r.notas && <small className="bloque suave">“{r.notas}”</small>}
                </td>
                <td>{r.clienteTelefono ? <a href={`tel:${r.clienteTelefono}`}>{r.clienteTelefono}</a> : '—'}</td>
                <td><code>{bloqueo ? '—' : r.codigo}</code></td>
                <td>{bloqueo ? '—' : soles(r.precio)}</td>
                {mostrarFecha && <td>{cancelada ? 'Cancelada' : r.pasada ? 'Pasada' : 'Confirmada'}</td>}
                <td>
                  {!cancelada && !r.pasada && (
                    <button type="button" className="boton secundario pequeno" onClick={() => onCancelar(r)}>
                      {bloqueo ? 'Quitar bloqueo' : 'Cancelar'}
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
