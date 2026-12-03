import { useEffect, useState } from 'react'
import { agendaDelDia, cancelarComoAdmin, confirmarPago, historial } from '../../api/admin'
import { listarSedes } from '../../api/sedes'
import EstadoCarga from '../../components/EstadoCarga'
import EditarReservaModal from '../../components/admin/EditarReservaModal'
import FormularioAdmin from '../../components/admin/FormularioAdmin'
import TablaReservas from '../../components/admin/TablaReservas'
import VisorEnVivo from '../../components/admin/VisorEnVivo'
import { IconoCalendario } from '../../components/Iconos'
import { useCarga } from '../../hooks/useCarga'
import { fechaCorta, hoyEnLima, minutosEnLima, soles, sumarDias } from '../../utils/fechas'

/** Cada cuánto se refresca la hora y la agenda cuando se mira el día de hoy. */
const REFRESCO_MS = 30000

/**
 * Agenda del día: quién juega en cada cancha, qué horas están bloqueadas y cuánto hay
 * confirmado o por pagar. Para hoy, cada cancha tiene al costado un visor en vivo (quién
 * juega ahora, quién jugó antes y quién sigue). Desde aquí se confirman pagos, se anotan
 * reservas a mano y se bloquean horas.
 */
export default function AdminAgendaPage() {
  const [fecha, setFecha] = useState(hoyEnLima())
  const [modo, setModo] = useState(null) // 'manual' | 'bloqueo' | null
  const [error, setError] = useState('')
  const [minutos, setMinutos] = useState(minutosEnLima())
  const [editando, setEditando] = useState(null)
  const agenda = useCarga(() => agendaDelDia(fecha), [fecha])
  const sedes = useCarga(listarSedes, [])
  // Lo que espera pago de CUALQUIER día (no solo el que se mira): es lo que el administrador tiene que atender primero.
  const porConfirmar = useCarga(() => historial({ desde: hoyEnLima(), hasta: sumarDias(hoyEnLima(), 30), estado: 'PENDIENTE' }), [])
  const recargarPorConfirmar = porConfirmar.recargar
  const esHoy = fecha === hoyEnLima()
  const recargarAgenda = agenda.recargar

  // "En vivo": el reloj avanza solo y la agenda se vuelve a pedir, para que aparezcan las
  // reservas nuevas, los pagos confirmados y los horarios que vencieron sin que nadie recargue.
  useEffect(() => {
    if (!esHoy) return undefined
    const tic = setInterval(() => {
      setMinutos(minutosEnLima())
      recargarAgenda()
      recargarPorConfirmar()
    }, REFRESCO_MS)
    return () => clearInterval(tic)
  }, [esHoy, recargarAgenda, recargarPorConfirmar])

  async function cancelar(r) {
    const que = r.tipo === 'BLOQUEO' ? 'el bloqueo' : `la reserva ${r.codigo} de ${r.cliente}`
    // Si ya se verificó el pago, cancelar libera el horario pero NO devuelve el dinero: eso se acuerda con el cliente.
    const pagada = r.estado === 'CONFIRMADA' && r.tipo === 'CLIENTE'
    const aviso = pagada
      ? ' Ya estaba pagada: al anularla las horas quedarán libres, pero la devolución del dinero la acuerdas tú con el cliente.'
      : ' Las horas quedarán libres.'
    if (!window.confirm(`¿Anular ${que}?${aviso}`)) return
    setError('')
    try {
      await cancelarComoAdmin(r.id)
      agenda.recargar()
      porConfirmar.recargar()
    } catch (err) {
      setError(err.message)
    }
  }

  async function confirmar(r) {
    if (!window.confirm(`¿Marcar como PAGADA la reserva ${r.codigo} de ${r.cliente} (${soles(r.precio)})? Ya debes haber verificado el comprobante. Le avisaremos por correo.`)) return
    setError('')
    try {
      await confirmarPago(r.id)
      agenda.recargar()
      porConfirmar.recargar()
    } catch (err) {
      setError(err.message)
    }
  }

  const filas = agenda.datos ?? []
  const reservasWeb = filas.filter((r) => r.tipo !== 'BLOQUEO')
  const suma = (lista) => lista.reduce((total, r) => total + Number(r.precio), 0)
  // Lo ya confirmado es plata segura; lo "por pagar" puede vencer y soltar el horario.
  const confirmadas = reservasWeb.filter((r) => r.estado === 'CONFIRMADA')
  const porPagar = reservasWeb.filter((r) => r.estado === 'PENDIENTE')
  // Las reservas de cada cancha, para dibujar una tabla por cancha y no una sola mezclada.
  const porCancha = new Map()
  for (const r of filas) porCancha.set(r.canchaId, [...(porCancha.get(r.canchaId) ?? []), r])
  const deCancha = (id) => (porCancha.get(id) ?? []).sort((x, y) => x.hora - y.hora)
  // "Cancha 2" antes que "Cancha 10": orden natural, no alfabético.
  const ordenadas = (canchas) => [...canchas].sort((x, y) => x.nombre.localeCompare(y.nombre, 'es', { numeric: true }))

  return (
    <div className="contenedor seccion">
      <h1>Agenda del día</h1>
      <div className="agenda-controles">
        <button type="button" className="boton secundario" onClick={() => setFecha(sumarDias(fecha, -1))}>‹ Día anterior</button>
        <input type="date" value={fecha} onChange={(e) => e.target.value && setFecha(e.target.value)} aria-label="Fecha de la agenda" />
        <button type="button" className="boton secundario" onClick={() => setFecha(sumarDias(fecha, 1))}>Día siguiente ›</button>
        <button type="button" className={esHoy ? 'boton atajo-hoy en-hoy' : 'boton atajo-hoy'} onClick={() => setFecha(hoyEnLima())}
          title="Atajo: vuelve a la agenda de hoy" aria-pressed={esHoy}>
          <IconoCalendario /> Hoy
        </button>
        <span className="espaciador" />
        <button type="button" className="boton" disabled={!sedes.datos} onClick={() => setModo('manual')}>+ Nueva reserva</button>
        <button type="button" className="boton secundario" disabled={!sedes.datos} onClick={() => setModo('bloqueo')}>Bloquear horas</button>
      </div>

      <EstadoCarga cargando={(agenda.cargando && !agenda.datos) || (sedes.cargando && !sedes.datos)}
        error={agenda.error || sedes.error} onReintentar={() => { agenda.recargar(); sedes.recargar() }} />
      {error && <p className="error" role="alert">{error}</p>}

      {agenda.datos && sedes.datos && (
        <>
          <section className="por-confirmar" aria-labelledby="por-confirmar-titulo">
            <h2 id="por-confirmar-titulo">
              Por confirmar pago
              <span className={(porConfirmar.datos?.length ?? 0) > 0 ? 'cuenta-pendiente hay' : 'cuenta-pendiente'}>{porConfirmar.datos?.length ?? 0}</span>
            </h2>
            {porConfirmar.datos && porConfirmar.datos.length > 0 ? (
              <>
                <p className="nota">Reservas que esperan tu verificación del comprobante. Si no se pagan a tiempo, el horario se libera solo.</p>
                <TablaReservas filas={porConfirmar.datos} mostrarFecha onCancelar={cancelar} onConfirmar={confirmar} />
              </>
            ) : (
              <p className="nota">No hay pagos por confirmar. Todo al día.</p>
            )}
          </section>

          <p className="agenda-total">
            <strong>{fechaCorta(fecha)}</strong>: {reservasWeb.length} reservas.
            Pagado: <strong>{soles(suma(confirmadas))}</strong> ({confirmadas.length}).
            Por pagar: <strong>{soles(suma(porPagar))}</strong> ({porPagar.length}).
          </p>
          {sedes.datos.map((sede) => (
            <div key={sede.id} className="agenda-sede">
              <h2 className="subtitulo">{sede.nombre}</h2>
              {ordenadas(sede.canchas).map((cancha) => {
                const delDia = deCancha(cancha.id)
                const cobrar = suma(delDia.filter((r) => r.tipo !== 'BLOQUEO'))
                return (
                  <section key={cancha.id} className="agenda-cancha" aria-label={`${cancha.nombre}, ${sede.nombre}`}>
                    <h3>
                      {/* Con una sola cancha que se llama igual que el local, repetir el nombre confunde. */}
                      {cancha.nombre === sede.nombre ? 'Cancha' : cancha.nombre} <small>({cancha.tipoEtiqueta}{cancha.techada && ', techada'})</small>
                      <span className="agenda-cuenta">
                        {delDia.length === 0 ? 'libre todo el día' : `${delDia.length} ${delDia.length === 1 ? 'reserva' : 'reservas'} · ${soles(cobrar)}`}
                      </span>
                    </h3>
                    <div className={esHoy ? 'agenda-cuerpo con-visor' : 'agenda-cuerpo'}>
                      <div className="agenda-tabla">
                        {delDia.length > 0
                          ? <TablaReservas filas={delDia} ocultarCancha onCancelar={cancelar} onConfirmar={confirmar} onEditar={setEditando} />
                          : <p className="nota">Sin reservas este día.</p>}
                      </div>
                      {esHoy && <VisorEnVivo filas={delDia} minutos={minutos} />}
                    </div>
                  </section>
                )
              })}
            </div>
          ))}
        </>
      )}

      {editando && (
        <EditarReservaModal reserva={editando} onCerrar={() => setEditando(null)}
          onGuardado={() => { setEditando(null); agenda.recargar() }} />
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
