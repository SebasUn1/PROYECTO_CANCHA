import { useState } from 'react'
import { agendaDelDia } from '../api/reservas'
import { useAuth } from '../auth/AuthContext'
import EstadoCarga from '../components/EstadoCarga'
import { useCarga } from '../hooks/useCarga'
import { fechaCorta, hoyEnLima, rangoHora, soles, sumarDias } from '../utils/fechas'

/**
 * Agenda del día para el administrador: quién juega en cada cancha y cuánto hay que
 * cobrar en el local. El backend es quien decide si se puede ver (403 si no eres
 * ADMIN); aquí solo se avisa con claridad en vez de mostrar una pantalla rota.
 */
export default function AgendaPage() {
  const { user } = useAuth()
  const [fecha, setFecha] = useState(hoyEnLima())
  const esAdmin = user?.role === 'ADMIN'
  const { datos, error, cargando, recargar } = useCarga(
    () => (esAdmin ? agendaDelDia(fecha) : Promise.resolve([])),
    [fecha, esAdmin],
  )

  if (!esAdmin) {
    return (
      <div className="contenedor seccion">
        <h1>Agenda</h1>
        <p>Esta sección es solo para el administrador del local.</p>
      </div>
    )
  }

  const total = (datos ?? []).reduce((suma, r) => suma + Number(r.precio), 0)
  const porSede = new Map()
  for (const r of datos ?? []) {
    porSede.set(r.sedeNombre, [...(porSede.get(r.sedeNombre) ?? []), r])
  }

  return (
    <div className="contenedor seccion">
      <h1>Agenda del día</h1>
      <div className="agenda-controles">
        <button type="button" className="boton secundario" onClick={() => setFecha(sumarDias(fecha, -1))}>
          Día anterior
        </button>
        <input type="date" value={fecha} onChange={(e) => e.target.value && setFecha(e.target.value)}
          aria-label="Fecha de la agenda" />
        <button type="button" className="boton secundario" onClick={() => setFecha(sumarDias(fecha, 1))}>
          Día siguiente
        </button>
      </div>

      <EstadoCarga cargando={cargando && !datos} error={error} onReintentar={recargar} />

      {datos && (
        <>
          <p className="agenda-total">
            <strong>{fechaCorta(fecha)}</strong>: {datos.length} {datos.length === 1 ? 'reserva' : 'reservas'}.
            Por cobrar en los locales: <strong>{soles(total)}</strong>
          </p>
          {datos.length === 0 && <p className="nota">Nadie ha reservado para este día todavía.</p>}
          {[...porSede.entries()].map(([sede, filas]) => (
            <div key={sede} className="agenda-sede">
              <h2 className="subtitulo">{sede}</h2>
              <table className="tabla">
                <thead>
                  <tr><th>Hora</th><th>Cancha</th><th>Cliente</th><th>Correo</th><th>Precio</th></tr>
                </thead>
                <tbody>
                  {filas.map((r) => (
                    <tr key={r.id}>
                      <td>{rangoHora(r.hora)}</td>
                      <td>{r.canchaNombre} ({r.canchaTipo})</td>
                      <td>{r.cliente}</td>
                      <td>{r.clienteEmail}</td>
                      <td>{soles(r.precio)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ))}
        </>
      )}
    </div>
  )
}
