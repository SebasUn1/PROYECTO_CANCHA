/**
 * API de DEMOSTRACIÓN, solo para trabajar el diseño sin levantar Java ni Docker.
 * Responde lo mismo que el backend real (mismas rutas, mismo JSON, mismos mensajes
 * de error) pero guarda todo en memoria: al apagarlo se pierden las reservas.
 * NO se despliega ni reemplaza al backend; la fuente de verdad son las migraciones
 * y los servicios de /backend.
 *
 * Para simular otra hora del día: MOCK_HORA=18 npm run demo  (en Windows cmd: set MOCK_HORA=18 && npm run demo).
 *
 * Administrador de la demo: admin@demo.local / demo-admin-1234 (en /admin). Los clientes no
 * tienen cuenta: reservan con nombre, correo y teléfono y gestionan su reserva con el código.
 */
import { createServer } from 'node:http'
import { hoyEnLima, horaEnLima as horaReal, sumarDias } from '../src/utils/fechas.js'

// MOCK_HORA=18 simula que son las 18:00 en Lima, para ver la portada con turnos libres
// aunque pruebes de noche. Solo afecta a esta API de demostración.
const horaEnLima = () => (process.env.MOCK_HORA ? Number(process.env.MOCK_HORA) : horaReal())

const TIPOS = { F5: 'Fútbol 5', F6: 'Fútbol 6', F7: 'Fútbol 7' }

// Mismos datos que backend/src/main/resources/db/migration/V3 + V7 (una sola cancha activa)
const SEDES = [
  {
    id: 2, slug: 'san-miguel', nombre: 'Campo Deportivo La 5', distrito: 'San Miguel',
    direccion: 'Av. La Paz 526', referencia: null,
    telefono: '+51 900 000 001',
    descripcion: 'Cancha de grass sintético en San Miguel. Reserva tu hora en línea y paga por Yape o transferencia.',
    servicios: [],
    horaApertura: 9, horaCierre: 24, horaNoche: 18,
    canchas: [
      { id: 4, nombre: 'Campo Deportivo La 5', tipo: 'F7', techada: false, precioDia: 80, precioNoche: 130 },
    ],
  },
]

// El backend real manda también la etiqueta legible del formato.
for (const sede of SEDES) for (const c of sede.canchas) c.tipoEtiqueta = TIPOS[c.tipo]

const canchaPorId = new Map(SEDES.flatMap((s) => s.canchas.map((c) => [c.id, { cancha: c, sede: s }])))

// Administrador de la demo (el real se crea con ADMIN_EMAIL / ADMIN_PASSWORD).
const ADMIN = { id: 1, name: 'Administrador', email: 'admin@demo.local', password: 'demo-admin-1234', role: 'ADMIN' }

// Cada reserva es UNA entrada con su duración (el backend real guarda una fila por hora; la API las junta).
const reservas = [] // { id, codigo, tipo, canchaId, fecha, hora, duracion, precio, estado, creadaEn, venceEn, nombre, email, telefono, notas }
let sigReserva = 1

// Pago por comprobante: la reserva de un cliente nace PENDIENTE y tiene este plazo para pagar.
// MOCK_MINUTOS_PAGO=1 npm run demo permite ver el vencimiento sin esperar 2 horas.
const MINUTOS_PAGO = Number(process.env.MOCK_MINUTOS_PAGO ?? 120)
/** El estado real ahora: una pendiente cuyo plazo pasó se ve como EXPIRADA, igual que el backend. */
const estadoReal = (r) => (r.estado === 'PENDIENTE' && Date.parse(r.venceEn) <= Date.now() ? 'EXPIRADA' : r.estado)
/** Ocupa el horario lo que espera pago (con plazo vigente) y lo ya confirmado. */
const ocupa = (r) => ['PENDIENTE', 'CONFIRMADA'].includes(estadoReal(r))

const ALFABETO = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'
const codigoNuevo = () => 'RES-' + Array.from({ length: 8 }, () => ALFABETO[Math.floor(Math.random() * ALFABETO.length)]).join('')

/** Ocupación de relleno para que la grilla se vea viva: determinista, sin azar. */
function ocupadaDeRelleno(canchaId, fecha, hora) {
  const dia = Number(fecha.slice(8, 10)) + Number(fecha.slice(5, 7)) * 31
  const probabilidad = hora >= 18 ? 62 : hora >= 15 ? 30 : 12
  return (canchaId * 37 + dia * 19 + hora * 23) % 100 < probabilidad
}

const turnoPasado = (fecha, hora) => {
  const hoy = hoyEnLima()
  return fecha < hoy || (fecha === hoy && hora <= horaEnLima())
}

const precioPara = (cancha, sede, hora) => (hora >= sede.horaNoche ? cancha.precioNoche : cancha.precioDia)

function ocupado(canchaId, fecha, hora) {
  return (
    ocupadaDeRelleno(canchaId, fecha, hora) ||
    reservas.some((r) => r.canchaId === canchaId && r.fecha === fecha && r.hora <= hora && hora < r.hora + r.duracion && ocupa(r))
  )
}

function disponibilidad(sede, fecha) {
  return {
    fecha,
    canchas: sede.canchas.map((c) => ({
      canchaId: c.id,
      horas: Array.from({ length: sede.horaCierre - sede.horaApertura }, (_, i) => {
        const hora = sede.horaApertura + i
        const estado = turnoPasado(fecha, hora) ? 'PASADA' : ocupado(c.id, fecha, hora) ? 'OCUPADA' : 'LIBRE'
        return { hora, estado, precio: precioPara(c, sede, hora) }
      }),
    })),
  }
}

function cancelable(r) {
  const estado = estadoReal(r)
  // Sin pago hecho no hay nada que devolver: se cancela hasta que empieza. Lo pagado exige 2 horas.
  if (estado === 'PENDIENTE') return !turnoPasado(r.fecha, r.hora)
  if (estado !== 'CONFIRMADA') return false
  const hoy = hoyEnLima()
  const horasHasta = (Date.parse(`${r.fecha}T00:00:00Z`) - Date.parse(`${hoy}T00:00:00Z`)) / 3600000 + r.hora - horaEnLima()
  return horasHasta >= 2
}

function dto(r, conCliente) {
  const { cancha, sede } = canchaPorId.get(r.canchaId)
  return {
    id: r.id, codigo: r.codigo, tipo: r.tipo, canchaId: cancha.id, canchaNombre: cancha.nombre,
    canchaTipo: TIPOS[cancha.tipo], sedeSlug: sede.slug, sedeNombre: sede.nombre, distrito: sede.distrito,
    sedeTelefono: sede.telefono, fecha: r.fecha, hora: r.hora, duracion: r.duracion, precio: r.precio,
    estado: estadoReal(r), cancelable: cancelable(r), pasada: turnoPasado(r.fecha, r.hora), creadaEn: r.creadaEn,
    venceEn: estadoReal(r) === 'PENDIENTE' ? r.venceEn : null,
    cliente: conCliente ? r.nombre : null, clienteEmail: conCliente ? r.email : null,
    clienteTelefono: conCliente ? r.telefono : null, notas: conCliente ? r.notas : null,
    deporte: r.deporte,
  }
}

class ErrorApi extends Error {
  constructor(status, mensaje) {
    super(mensaje)
    this.status = status
  }
}

/** Solo el administrador de la demo: un token "mock.<correo en base64>". */
function adminDe(req) {
  const token = (req.headers.authorization ?? '').replace('Bearer ', '')
  if (!token.startsWith('mock.')) throw new ErrorApi(401, 'No autenticado')
  const email = Buffer.from(token.slice(5), 'base64url').toString()
  if (email !== ADMIN.email) throw new ErrorApi(401, 'No autenticado')
  return ADMIN
}

const publico = (u) => ({ id: u.id, name: u.name, email: u.email, role: u.role })
const sesion = (u) => ({ token: `mock.${Buffer.from(u.email).toString('base64url')}`, user: publico(u) })

/**
 * Valida y guarda las horas de una reserva. `tipo`: CLIENTE (con las reglas del cliente),
 * MANUAL o BLOQUEO (las del administrador).
 */
function apartar(tipo, { canchaId, fecha, hora, duracion = 1, nombre, email, telefono, notas, deporte = 'FUTBOL', precio: precioAcordado }) {
  // Un evento solo lo anota el administrador, y con precio acordado.
  const permitidos = tipo === 'CLIENTE' ? /^(FUTBOL|VOLEY)$/i : /^(FUTBOL|VOLEY|EVENTO)$/i
  if (!permitidos.test(deporte)) throw new ErrorApi(400, tipo === 'CLIENTE' ? 'deporte: debe ser FUTBOL o VOLEY' : 'deporte: debe ser FUTBOL, VOLEY o EVENTO')
  if (/^EVENTO$/i.test(deporte) && precioAcordado == null) throw new ErrorApi(400, 'Indica el precio del evento')
  if (precioAcordado != null && (!Number.isFinite(Number(precioAcordado)) || Number(precioAcordado) < 0)) throw new ErrorApi(400, 'precio: debe ser un monto válido')
  const par = canchaPorId.get(canchaId)
  if (!par) throw new ErrorApi(404, 'No encontramos esa cancha')
  const { cancha, sede } = par
  const hoy = hoyEnLima()
  const admin = tipo !== 'CLIENTE'
  const max = admin ? 12 : 3
  if (!Number.isInteger(duracion) || duracion < 1 || duracion > max) throw new ErrorApi(400, `duracion: debe estar entre 1 y ${max}`)
  if (telefono && !/^\d{9}$/.test(telefono)) throw new ErrorApi(400, 'telefono: debe tener 9 dígitos')
  if (tipo === 'CLIENTE' && (!nombre?.trim() || !/^\S+@\S+\.\S+$/.test(email ?? '') || !telefono)) {
    throw new ErrorApi(400, 'Completa nombre, correo y teléfono de 9 dígitos')
  }
  if (hora < sede.horaApertura || hora >= sede.horaCierre) throw new ErrorApi(400, 'Esa hora está fuera del horario de atención de la sede')
  if (hora + duracion > sede.horaCierre) throw new ErrorApi(400, 'Esa reserva terminaría después del cierre de la sede. Elige menos horas')
  if (fecha < hoy) throw new ErrorApi(400, 'Esa fecha ya pasó')
  if (tipo === 'CLIENTE') {
    if (fecha > sumarDias(hoy, 30)) throw new ErrorApi(400, 'Solo se puede reservar hasta 30 días adelante')
    if (turnoPasado(fecha, hora)) throw new ErrorApi(400, 'Ese horario ya empezó. Elige uno más tarde')
    const correo = email.trim().toLowerCase()
    const pendientes = reservas.filter((r) => r.tipo === 'CLIENTE' && r.email === correo && ocupa(r) && !turnoPasado(r.fecha, r.hora))
    if (pendientes.length >= 5) throw new ErrorApi(400, 'Ya tienes 5 reservas por jugar con ese correo. Cancela una o espera a jugarla para reservar otra')
  }
  const horas = Array.from({ length: duracion }, (_, i) => hora + i)
  if (horas.some((h) => ocupado(cancha.id, fecha, h))) {
    throw new ErrorApi(400, admin ? 'Ese horario ya está ocupado (reserva o bloqueo). Cancélalo primero' : 'Ese horario ya fue reservado. Elige otro')
  }
  // Con precio acordado (descuento, evento) manda ese total; si no, la tarifa de cada hora.
  const precio = tipo === 'BLOQUEO' ? 0
    : tipo !== 'CLIENTE' && precioAcordado != null ? Number(precioAcordado)
    : horas.reduce((suma, h) => suma + precioPara(cancha, sede, h), 0)
  const r = {
    id: sigReserva++, codigo: codigoNuevo(), tipo, canchaId, fecha, hora, duracion, precio,
    // Solo lo que reserva un cliente espera pago; lo anotado a mano y los bloqueos nacen confirmados.
    estado: tipo === 'CLIENTE' ? 'PENDIENTE' : 'CONFIRMADA',
    venceEn: tipo === 'CLIENTE' ? new Date(Date.now() + MINUTOS_PAGO * 60000).toISOString() : null,
    creadaEn: new Date().toISOString(), nombre: tipo === 'BLOQUEO' ? 'Bloqueo' : nombre.trim(),
    email: email ? email.trim().toLowerCase() : null, telefono: telefono || null, notas: notas || null, deporte: deporte.toUpperCase(),
  }
  reservas.push(r)
  return r
}

/** Las de un cliente por código (un bloqueo no se consulta por código). */
function delCliente(codigo) {
  const r = reservas.find((x) => x.codigo === String(codigo).trim().toUpperCase() && x.tipo !== 'BLOQUEO')
  if (!r) throw new ErrorApi(404, 'No encontramos una reserva con ese código')
  return r
}

const turnoEmpezado = (r) => turnoPasado(r.fecha, r.hora)

function verificarCancelable(r) {
  const estado = estadoReal(r)
  if (estado === 'CANCELADA') throw new ErrorApi(400, 'Esa reserva ya estaba cancelada')
  if (estado === 'EXPIRADA') throw new ErrorApi(400, 'Esa reserva venció por falta de pago y el horario ya se liberó')
}

function atender(req, url, cuerpo) {
  const { pathname: ruta, searchParams: q } = url
  const m = req.method

  if (m === 'POST' && ruta === '/api/auth/login') {
    const correo = String(cuerpo.email ?? '').trim().toLowerCase()
    if (correo !== ADMIN.email || cuerpo.password !== ADMIN.password) throw new ErrorApi(401, 'Credenciales inválidas')
    return [200, sesion(ADMIN)]
  }
  if (m === 'GET' && ruta === '/api/auth/me') return [200, publico(adminDe(req))]

  if (m === 'GET' && ruta === '/api/sedes') return [200, SEDES]
  const sedeRuta = ruta.match(/^\/api\/sedes\/([^/]+)(\/disponibilidad)?$/)
  if (m === 'GET' && sedeRuta) {
    const sede = SEDES.find((s) => s.slug === sedeRuta[1])
    if (!sede) throw new ErrorApi(404, 'No encontramos esa sede')
    if (!sedeRuta[2]) return [200, sede]
    const fecha = q.get('fecha') ?? hoyEnLima()
    if (!/^\d{4}-\d{2}-\d{2}$/.test(fecha)) throw new ErrorApi(400, 'Valor inválido en «fecha»')
    return [200, disponibilidad(sede, fecha)]
  }

  // --- Público: sin cuenta, con código ---
  if (m === 'POST' && ruta === '/api/reservas') return [201, dto(apartar('CLIENTE', cuerpo), false)]
  const porCodigo = ruta.match(/^\/api\/reservas\/([^/]+)$/)
  if (m === 'GET' && porCodigo) return [200, dto(delCliente(decodeURIComponent(porCodigo[1])), false)]
  if (m === 'DELETE' && porCodigo) {
    const r = delCliente(decodeURIComponent(porCodigo[1]))
    verificarCancelable(r)
    if (turnoEmpezado(r)) throw new ErrorApi(400, 'No se puede cancelar una reserva que ya empezó')
    if (!cancelable(r)) {
      const { sede } = canchaPorId.get(r.canchaId)
      throw new ErrorApi(400, `Faltan menos de 2 horas: ya no se puede cancelar desde la web. Llama al administrador al ${sede.telefono} para cambiarla`)
    }
    r.estado = 'CANCELADA'
    return [200, dto(r, false)]
  }

  // --- Administrador ---
  if (ruta.startsWith('/api/admin/')) {
    adminDe(req)
    if (m === 'GET' && ruta === '/api/admin/agenda') {
      const fecha = q.get('fecha') ?? hoyEnLima()
      // La ocupación de relleno no tiene dueño, así que la agenda solo lista reservas reales.
      return [200, reservas.filter((r) => r.fecha === fecha && ocupa(r))
        .sort((a, b) => canchaPorId.get(a.canchaId).sede.id - canchaPorId.get(b.canchaId).sede.id || a.canchaId - b.canchaId || a.hora - b.hora)
        .map((r) => dto(r, true))]
    }
    if (m === 'GET' && ruta === '/api/admin/historial') {
      const desde = q.get('desde')
      const hasta = q.get('hasta')
      if (!desde || !hasta || hasta < desde) throw new ErrorApi(400, 'Indica un rango de fechas válido (desde y hasta)')
      if ((Date.parse(hasta) - Date.parse(desde)) / 86400000 > 92) throw new ErrorApi(400, 'El rango puede abarcar como máximo 92 días')
      const sede = q.get('sede')
      const estado = q.get('estado')
      const texto = (q.get('q') ?? '').trim().toLowerCase()
      return [200, reservas
        .filter((r) => r.fecha >= desde && r.fecha <= hasta)
        .filter((r) => !sede || canchaPorId.get(r.canchaId).sede.slug === sede)
        .filter((r) => !estado || estadoReal(r) === estado.toUpperCase())
        .filter((r) => !texto || r.codigo.toLowerCase().includes(texto) || r.nombre.toLowerCase().includes(texto) || (r.telefono ?? '').includes(texto))
        .sort((a, b) => `${b.fecha}${String(b.hora).padStart(2, '0')}`.localeCompare(`${a.fecha}${String(a.hora).padStart(2, '0')}`))
        .map((r) => dto(r, true))]
    }
    if (m === 'POST' && ruta === '/api/admin/reservas') {
      if (!cuerpo.nombre?.trim()) throw new ErrorApi(400, 'nombre: no debe estar vacío')
      return [201, dto(apartar('MANUAL', cuerpo), true)]
    }
    if (m === 'POST' && ruta === '/api/admin/bloqueos') {
      if (!cuerpo.motivo?.trim()) throw new ErrorApi(400, 'motivo: no debe estar vacío')
      return [201, dto(apartar('BLOQUEO', { ...cuerpo, notas: cuerpo.motivo.trim() }), true)]
    }
    const confirmar = ruta.match(/^\/api\/admin\/reservas\/(\d+)\/confirmar$/)
    if (m === 'POST' && confirmar) {
      const r = reservas.find((x) => x.id === Number(confirmar[1]))
      if (!r) throw new ErrorApi(404, 'No encontramos esa reserva')
      const estado = estadoReal(r)
      if (estado === 'CONFIRMADA') throw new ErrorApi(400, 'Esa reserva ya estaba confirmada')
      if (estado === 'CANCELADA') throw new ErrorApi(400, 'Esa reserva fue cancelada: no se puede confirmar')
      if (turnoEmpezado(r)) throw new ErrorApi(400, 'No se puede confirmar una reserva que ya empezó')
      // Un comprobante tardío se acepta si el horario sigue libre.
      const tomado = reservas.some((x) => x !== r && x.canchaId === r.canchaId && x.fecha === r.fecha && ocupa(x)
        && x.hora < r.hora + r.duracion && r.hora < x.hora + x.duracion)
      if (tomado) throw new ErrorApi(400, 'Ese horario ya lo tomó otra persona: no se puede confirmar')
      r.estado = 'CONFIRMADA'
      r.venceEn = null
      return [200, dto(r, true)]
    }
    const editar = ruta.match(/^\/api\/admin\/reservas\/(\d+)$/)
    if (m === 'PATCH' && editar) {
      const r = reservas.find((x) => x.id === Number(editar[1]))
      if (!r) throw new ErrorApi(404, 'No encontramos esa reserva')
      const { duracion, precio } = cuerpo
      if (duracion == null && precio == null) throw new ErrorApi(400, 'Indica la nueva duración o el nuevo precio')
      if (duracion != null && (!Number.isInteger(duracion) || duracion < 1 || duracion > 12)) throw new ErrorApi(400, 'duracion: debe estar entre 1 y 12')
      if (precio != null && (!Number.isFinite(Number(precio)) || Number(precio) < 0)) throw new ErrorApi(400, 'precio: debe ser un monto válido')
      if (r.tipo === 'BLOQUEO') throw new ErrorApi(400, 'Un bloqueo no se edita: quítalo y vuelve a bloquear')
      if (estadoReal(r) !== 'CONFIRMADA') throw new ErrorApi(400, 'Solo se puede editar una reserva confirmada. Si aún espera pago, confírmala primero')
      const { cancha, sede } = canchaPorId.get(r.canchaId)
      if (duracion != null && duracion > r.duracion) {
        if (r.hora + duracion > sede.horaCierre) throw new ErrorApi(400, 'Esa reserva terminaría después del cierre de la sede. Elige menos horas')
        for (let h = r.hora + r.duracion; h < r.hora + duracion; h++) {
          if (ocupado(cancha.id, r.fecha, h)) throw new ErrorApi(400, `No se puede alargar: la hora de las ${h}:00 ya está ocupada`)
          r.precio += precioPara(cancha, sede, h)
        }
      } else if (duracion != null && duracion < r.duracion) {
        r.precio = Math.round((r.precio * duracion / r.duracion) * 100) / 100
      }
      if (duracion != null) r.duracion = duracion
      if (precio != null) r.precio = Number(precio)
      return [200, dto(r, true)]
    }
    if (m === 'GET' && ruta === '/api/admin/contabilidad') {
      const mes = q.get('mes') ?? hoyEnLima().slice(0, 7)
      if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(mes)) throw new ErrorApi(400, 'Valor inválido en «mes»')
      const delMes = reservas.filter((r) => r.tipo !== 'BLOQUEO' && r.fecha.startsWith(mes))
      const pagadas = delMes.filter((r) => estadoReal(r) === 'CONFIRMADA')
      const pendientes = delMes.filter((r) => estadoReal(r) === 'PENDIENTE')
      const suma = (lista) => lista.reduce((t, r) => t + Number(r.precio), 0)
      const lineas = [['FUTBOL', 'Fútbol'], ['VOLEY', 'Vóley'], ['EVENTO', 'Evento']].map(([deporte, etiqueta]) => {
        const l = pagadas.filter((r) => r.deporte === deporte)
        return { deporte, etiqueta, reservas: l.length, horas: l.reduce((t, r) => t + r.duracion, 0), total: suma(l) }
      })
      return [200, { mes, lineas, reservas: pagadas.length, total: suma(pagadas), reservasPorCobrar: pendientes.length, porCobrar: suma(pendientes) }]
    }
    const borrar = ruta.match(/^\/api\/admin\/reservas\/(\d+)$/)
    if (m === 'DELETE' && borrar) {
      const r = reservas.find((x) => x.id === Number(borrar[1]))
      if (!r) throw new ErrorApi(404, 'No encontramos esa reserva')
      verificarCancelable(r)
      if (turnoEmpezado(r)) throw new ErrorApi(400, 'No se puede cancelar una reserva que ya empezó')
      r.estado = 'CANCELADA'
      return [200, dto(r, true)]
    }
  }
  throw new ErrorApi(404, 'Ruta no encontrada')
}

export function iniciarMock(puerto = 8080) {
  const servidor = createServer((req, res) => {
    let texto = ''
    req.on('data', (parte) => (texto += parte))
    req.on('end', () => {
      let status = 200
      let cuerpo
      try {
        const url = new URL(req.url, 'http://localhost')
        ;[status, cuerpo] = atender(req, url, texto ? JSON.parse(texto) : {})
      } catch (err) {
        status = err instanceof ErrorApi ? err.status : 500
        cuerpo = { error: err instanceof ErrorApi ? err.message : 'Internal Server Error' }
        if (!(err instanceof ErrorApi)) console.error(err)
      }
      res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' })
      res.end(JSON.stringify(cuerpo))
    })
  })
  servidor.listen(puerto, () => console.log(`API de demostración en http://localhost:${puerto} (datos en memoria)`))
  return servidor
}

if (import.meta.url === `file://${process.argv[1]}`) iniciarMock()
