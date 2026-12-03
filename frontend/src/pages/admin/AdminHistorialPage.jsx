import { useState } from 'react'
import { cancelarComoAdmin, confirmarPago, historial } from '../../api/admin'
import { listarSedes } from '../../api/sedes'
import EstadoCarga from '../../components/EstadoCarga'
import EditarReservaModal from '../../components/admin/EditarReservaModal'
import TablaReservas from '../../components/admin/TablaReservas'
import { useCarga } from '../../hooks/useCarga'
import { hoyEnLima, soles, sumarDias } from '../../utils/fechas'

/** Todas las reservas de un rango de fechas, canceladas incluidas, con filtros. */
export default function AdminHistorialPage() {
  const hoy = hoyEnLima()
  const [filtros, setFiltros] = useState({ desde: sumarDias(hoy, -30), hasta: sumarDias(hoy, 30), sede: '', estado: '', q: '' })
  // Lo que se pide al servidor solo cambia al tocar "Buscar", no con cada tecla.
  const [aplicados, setAplicados] = useState(filtros)
  const [error, setError] = useState('')
  const [editando, setEditando] = useState(null)
  const lista = useCarga(() => historial(aplicados), [aplicados])
  const sedes = useCarga(listarSedes, [])

  const cambiar = (e) => setFiltros({ ...filtros, [e.target.name]: e.target.value })

  async function confirmar(r) {
    if (!window.confirm(`¿Marcar como PAGADA la reserva ${r.codigo} de ${r.cliente} (${soles(r.precio)})? Ya debes haber verificado el comprobante. Le avisaremos por correo.`)) return
    setError('')
    try {
      await confirmarPago(r.id)
      lista.recargar()
    } catch (err) {
      setError(err.message)
    }
  }

  async function cancelar(r) {
    const que = r.tipo === 'BLOQUEO' ? 'el bloqueo' : `la reserva ${r.codigo} de ${r.cliente}`
    if (!window.confirm(`¿Anular ${que}? Las horas quedarán libres.`)) return
    setError('')
    try {
      await cancelarComoAdmin(r.id)
      lista.recargar()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <div className="contenedor seccion">
      <h1>Historial</h1>
      <form className="filtros" onSubmit={(e) => { e.preventDefault(); setAplicados(filtros) }}>
        <label className="campo" htmlFor="h-desde"><span>Desde</span>
          <input id="h-desde" name="desde" type="date" value={filtros.desde} onChange={cambiar} required /></label>
        <label className="campo" htmlFor="h-hasta"><span>Hasta</span>
          <input id="h-hasta" name="hasta" type="date" value={filtros.hasta} onChange={cambiar} required /></label>
        <label className="campo" htmlFor="h-sede"><span>Sede</span>
          <select id="h-sede" name="sede" value={filtros.sede} onChange={cambiar}>
            <option value="">Todas</option>
            {(sedes.datos ?? []).map((s) => <option key={s.id} value={s.slug}>{s.nombre}</option>)}
          </select></label>
        <label className="campo" htmlFor="h-estado"><span>Estado</span>
          <select id="h-estado" name="estado" value={filtros.estado} onChange={cambiar}>
            <option value="">Todos</option>
            <option value="PENDIENTE">Por pagar</option>
            <option value="CONFIRMADA">Pagadas</option>
            <option value="CANCELADA">Anuladas</option>
            <option value="EXPIRADA">Vencidas (sin pago)</option>
          </select></label>
        <label className="campo" htmlFor="h-q"><span>Buscar</span>
          <input id="h-q" name="q" value={filtros.q} onChange={cambiar} placeholder="Código, nombre o teléfono" /></label>
        <button type="submit" className="boton">Buscar</button>
      </form>

      <EstadoCarga cargando={lista.cargando && !lista.datos} error={lista.error} onReintentar={lista.recargar} />
      {error && <p className="error" role="alert">{error}</p>}
      {lista.datos && (
        lista.datos.length === 0
          ? <p className="nota">No hay reservas con esos filtros.</p>
          : (
            <>
              <p className="nota">{lista.datos.length} {lista.datos.length === 1 ? 'resultado' : 'resultados'} (máximo 500; el rango puede abarcar hasta 92 días).</p>
              <TablaReservas filas={lista.datos} mostrarFecha onCancelar={cancelar} onConfirmar={confirmar} onEditar={setEditando} />
            </>
          )
      )}
      {editando && (
        <EditarReservaModal reserva={editando} onCerrar={() => setEditando(null)}
          onGuardado={() => { setEditando(null); lista.recargar() }} />
      )}
    </div>
  )
}
