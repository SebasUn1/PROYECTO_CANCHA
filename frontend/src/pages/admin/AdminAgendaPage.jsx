import { useState } from 'react'
import { agendaDelDia, cancelarComoAdmin } from '../../api/admin'
import { listarSedes } from '../../api/sedes'
import EstadoCarga from '../../components/EstadoCarga'
import FormularioAdmin from '../../components/admin/FormularioAdmin'
import TablaReservas from '../../components/admin/TablaReservas'
import { useCarga } from '../../hooks/useCarga'
import { fechaCorta, hoyEnLima, soles, sumarDias } from '../../utils/fechas'

/**
 * Agenda del día: quién juega en cada cancha, qué horas están bloqueadas y cuánto hay que
 * cobrar en el local. Desde aquí se anotan reservas a mano y se bloquean horas.
 */
export default function AdminAgendaPage() {
  const [fecha, setFecha] = useState(hoyEnLima())
  const [modo, setModo] = useState(null) // 'manual' | 'bloqueo' | null
  const [error, setError] = useState('')
  const agenda = useCarga(() => agendaDelDia(fecha), [fecha])
  const sedes = useCarga(listarSedes, [])

  async function cancelar(r) {
    const que = r.tipo === 'BLOQUEO' ? 'el bloqueo' : `la reserva ${r.codigo} de ${r.cliente}`
    if (!window.confirm(`¿Cancelar ${que}? Las horas quedarán libres.`)) return
    setError('')
    try {
      await cancelarComoAdmin(r.id)
      agenda.recargar()
    } catch (err) {
      setError(err.message)
    }
  }

  const filas = agenda.datos ?? []
  const porCobrar = filas.filter((r) => r.tipo !== 'BLOQUEO').reduce((suma, r) => suma + Number(r.precio), 0)
  const porSede = new Map()
  for (const r of filas) porSede.set(r.sedeNombre, [...(porSede.get(r.sedeNombre) ?? []), r])

  return (
    <div className="contenedor seccion">
      <h1>Agenda del día</h1>
      <div className="agenda-controles">
        <button type="button" className="boton secundario" onClick={() => setFecha(sumarDias(fecha, -1))}>‹ Día anterior</button>
        <input type="date" value={fecha} onChange={(e) => e.target.value && setFecha(e.target.value)} aria-label="Fecha de la agenda" />
        <button type="button" className="boton secundario" onClick={() => setFecha(sumarDias(fecha, 1))}>Día siguiente ›</button>
        <button type="button" className="boton secundario" onClick={() => setFecha(hoyEnLima())}>Hoy</button>
        <span className="espaciador" />
        <button type="button" className="boton" disabled={!sedes.datos} onClick={() => setModo('manual')}>+ Nueva reserva</button>
        <button type="button" className="boton secundario" disabled={!sedes.datos} onClick={() => setModo('bloqueo')}>Bloquear horas</button>
      </div>

      <EstadoCarga cargando={agenda.cargando && !agenda.datos} error={agenda.error} onReintentar={agenda.recargar} />
      {error && <p className="error" role="alert">{error}</p>}

      {agenda.datos && (
        <>
          <p className="agenda-total">
            <strong>{fechaCorta(fecha)}</strong>: {filas.filter((r) => r.tipo !== 'BLOQUEO').length} reservas.
            Por cobrar en los locales: <strong>{soles(porCobrar)}</strong>
          </p>
          {filas.length === 0 && <p className="nota">No hay reservas ni bloqueos para este día.</p>}
          {[...porSede.entries()].map(([sede, grupo]) => (
            <div key={sede} className="agenda-sede">
              <h2 className="subtitulo">{sede}</h2>
              <TablaReservas filas={grupo} onCancelar={cancelar} />
            </div>
          ))}
        </>
      )}

      {modo && sedes.datos && (
        <FormularioAdmin
          modo={modo} sedes={sedes.datos} fechaInicial={fecha}
          onGuardado={() => { setModo(null); agenda.recargar() }}
          onCerrar={() => setModo(null)}
        />
      )}
    </div>
  )
}
