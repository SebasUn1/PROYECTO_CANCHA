/**
 * API de DEMOSTRACIÓN, solo para trabajar el diseño sin levantar Java ni Docker.
 * Responde lo mismo que el backend real (mismas rutas, mismo JSON, mismos mensajes
 * de error) pero guarda todo en memoria: al apagarlo se pierden usuarios y reservas.
 * NO se despliega ni reemplaza al backend; la fuente de verdad son las migraciones
 * y los servicios de /backend.
 *
 * Para simular otra hora del día: MOCK_HORA=18 npm run demo  (en Windows cmd: set MOCK_HORA=18 && npm run demo).
 *
 * Usuarios: cualquier correo se registra; si empieza con "admin" recibe el rol ADMIN
 * (en el backend real el ADMIN se asigna por SQL, nunca desde la API).
 */
import { createServer } from 'node:http'
import { hoyEnLima, horaEnLima as horaReal, sumarDias } from '../src/utils/fechas.js'

// MOCK_HORA=18 simula que son las 18:00 en Lima, para ver la portada con turnos libres
// aunque pruebes de noche. Solo afecta a esta API de demostración.
const horaEnLima = () => (process.env.MOCK_HORA ? Number(process.env.MOCK_HORA) : horaReal())

const TIPOS = { F5: 'Fútbol 5', F6: 'Fútbol 6', F7: 'Fútbol 7' }

// Mismos datos que backend/src/main/resources/db/migration/V3__datos_demo.sql
const SEDES = [
  {
    id: 1, slug: 'los-olivos', nombre: 'Cancha Viva Los Olivos', distrito: 'Los Olivos',
    direccion: 'Av. Carlos Izaguirre 1450', referencia: 'A dos cuadras del paradero principal',
    telefono: '+51 900 000 001',
    descripcion: 'La sede más grande del norte: tres canchas de grass sintético con luz de estadio y graderías para los hinchas.',
    servicios: ['Vestuarios', 'Estacionamiento', 'Cafetería', 'Graderías', 'Wi-Fi'],
    horaApertura: 8, horaCierre: 24, horaNoche: 18,
    canchas: [
      { id: 1, nombre: 'Cancha 1', tipo: 'F7', techada: false, precioDia: 70, precioNoche: 110 },
      { id: 2, nombre: 'Cancha 2', tipo: 'F7', techada: false, precioDia: 70, precioNoche: 110 },
      { id: 3, nombre: 'Cancha 3', tipo: 'F5', techada: true, precioDia: 60, precioNoche: 90 },
    ],
  },
  {
    id: 2, slug: 'san-miguel', nombre: 'Cancha Viva San Miguel', distrito: 'San Miguel',
    direccion: 'Av. La Marina 2310', referencia: 'Frente al parque, al costado de la botica',
    telefono: '+51 900 000 002',
    descripcion: 'Dos canchas a minutos de la Costa Verde. Buena para jugar después del trabajo.',
    servicios: ['Vestuarios', 'Estacionamiento', 'Bebidas'],
    horaApertura: 9, horaCierre: 24, horaNoche: 18,
    canchas: [
      { id: 4, nombre: 'Cancha 1', tipo: 'F7', techada: false, precioDia: 80, precioNoche: 120 },
      { id: 5, nombre: 'Cancha 2', tipo: 'F6', techada: false, precioDia: 70, precioNoche: 100 },
    ],
  },
  {
    id: 3, slug: 'surco', nombre: 'Cancha Viva Surco', distrito: 'Santiago de Surco',
    direccion: 'Av. Primavera 1890', referencia: 'Por el centro comercial, ingreso por la calle lateral',
    telefono: '+51 900 000 003',
    descripcion: 'Tres canchas, una de ellas techada para jugar aunque llueva o caiga la garúa.',
    servicios: ['Vestuarios', 'Duchas', 'Estacionamiento', 'Cafetería', 'Wi-Fi'],
    horaApertura: 8, horaCierre: 23, horaNoche: 18,
    canchas: [
      { id: 6, nombre: 'Cancha 1', tipo: 'F7', techada: false, precioDia: 90, precioNoche: 140 },
      { id: 7, nombre: 'Cancha 2', tipo: 'F7', techada: true, precioDia: 100, precioNoche: 150 },
      { id: 8, nombre: 'Cancha 3', tipo: 'F5', techada: false, precioDia: 70, precioNoche: 110 },
    ],
  },
  {
    id: 4, slug: 'ate', nombre: 'Cancha Viva Ate', distrito: 'Ate',
    direccion: 'Av. Nicolás Ayllón 3300', referencia: 'Cerca al óvalo, a una cuadra de la avenida',
    telefono: '+51 900 000 004',
    descripcion: 'Dos canchas amplias con estacionamiento propio. Se llena rápido los fines de semana.',
    servicios: ['Vestuarios', 'Estacionamiento', 'Parrillas'],
    horaApertura: 10, horaCierre: 24, horaNoche: 18,
    canchas: [
      { id: 9, nombre: 'Cancha 1', tipo: 'F7', techada: false, precioDia: 60, precioNoche: 95 },
      { id: 10, nombre: 'Cancha 2', tipo: 'F6', techada: false, precioDia: 55, precioNoche: 85 },
    ],
  },
]

// El backend real manda también la etiqueta legible del formato.
for (const sede of SEDES) for (const c of sede.canchas) c.tipoEtiqueta = TIPOS[c.tipo]

const canchaPorId = new Map(SEDES.flatMap((s) => s.canchas.map((c) => [c.id, { cancha: c, sede: s }])))
const usuarios = new Map() // email -> { id, name, email, password, role }
const reservas = [] // { id, canchaId, userId, fecha, hora, precio, estado }
let sigUsuario = 1
let sigReserva = 1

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
    reservas.some((r) => r.canchaId === canchaId && r.fecha === fecha && r.hora === hora && r.estado === 'CONFIRMADA')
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
  if (r.estado !== 'CONFIRMADA') return false
  const hoy = hoyEnLima()
  const horasHasta = (Date.parse(`${r.fecha}T00:00:00Z`) - Date.parse(`${hoy}T00:00:00Z`)) / 3600000 + r.hora - horaEnLima()
  return horasHasta >= 2
}

function dto(r, conCliente) {
  const { cancha, sede } = canchaPorId.get(r.canchaId)
  const user = [...usuarios.values()].find((u) => u.id === r.userId)
  return {
    id: r.id, canchaId: cancha.id, canchaNombre: cancha.nombre, canchaTipo: TIPOS[cancha.tipo],
    sedeSlug: sede.slug, sedeNombre: sede.nombre, distrito: sede.distrito, fecha: r.fecha, hora: r.hora,
    precio: r.precio, estado: r.estado, cancelable: cancelable(r), pasada: turnoPasado(r.fecha, r.hora),
    cliente: conCliente ? user.name : null, clienteEmail: conCliente ? user.email : null,
  }
}

class ErrorApi extends Error {
  constructor(status, mensaje) {
    super(mensaje)
    this.status = status
  }
}

function usuarioDe(req) {
  const token = (req.headers.authorization ?? '').replace('Bearer ', '')
  if (!token.startsWith('mock.')) throw new ErrorApi(401, 'No autenticado')
  const email = Buffer.from(token.slice(5), 'base64url').toString()
  const user = usuarios.get(email)
  if (!user) throw new ErrorApi(401, 'No autenticado')
  return user
}

const publico = (u) => ({ id: u.id, name: u.name, email: u.email, role: u.role })
const sesion = (u) => ({ token: `mock.${Buffer.from(u.email).toString('base64url')}`, user: publico(u) })

function crearReserva(user, { canchaId, fecha, hora }) {
  const par = canchaPorId.get(canchaId)
  if (!par) throw new ErrorApi(404, 'No encontramos esa cancha')
  const { cancha, sede } = par
  const hoy = hoyEnLima()
  if (hora < sede.horaApertura || hora >= sede.horaCierre) throw new ErrorApi(400, 'Esa hora está fuera del horario de atención de la sede')
  if (fecha < hoy) throw new ErrorApi(400, 'Esa fecha ya pasó')
  if (fecha > sumarDias(hoy, 30)) throw new ErrorApi(400, 'Solo se puede reservar hasta 30 días adelante')
  if (turnoPasado(fecha, hora)) throw new ErrorApi(400, 'Ese horario ya empezó. Elige uno más tarde')
  const pendientes = reservas.filter((r) => r.userId === user.id && r.estado === 'CONFIRMADA' && !turnoPasado(r.fecha, r.hora))
  if (pendientes.length >= 5) throw new ErrorApi(400, 'Ya tienes 5 reservas pendientes. Cancela una o espera a jugarla para reservar otra')
  if (ocupado(cancha.id, fecha, hora)) throw new ErrorApi(400, 'Ese horario ya fue reservado. Elige otro')
  const r = { id: sigReserva++, canchaId, userId: user.id, fecha, hora, precio: precioPara(cancha, sede, hora), estado: 'CONFIRMADA' }
  reservas.push(r)
  return dto(r, false)
}

function atender(req, url, cuerpo) {
  const { pathname: ruta, searchParams: q } = url
  const m = req.method

  if (m === 'POST' && ruta === '/api/auth/register') {
    const email = String(cuerpo.email ?? '').trim().toLowerCase()
    if (!cuerpo.name || !email) throw new ErrorApi(400, 'Datos inválidos')
    if (String(cuerpo.password ?? '').length < 8) throw new ErrorApi(400, 'password: la contraseña debe tener al menos 8 caracteres')
    if (usuarios.has(email)) throw new ErrorApi(400, 'El email ya está registrado')
    const u = { id: sigUsuario++, name: cuerpo.name.trim(), email, password: cuerpo.password, role: email.startsWith('admin') ? 'ADMIN' : 'USER' }
    usuarios.set(email, u)
    return [201, sesion(u)]
  }
  if (m === 'POST' && ruta === '/api/auth/login') {
    const u = usuarios.get(String(cuerpo.email ?? '').trim().toLowerCase())
    if (!u || u.password !== cuerpo.password) throw new ErrorApi(401, 'Credenciales inválidas')
    return [200, sesion(u)]
  }
  if (m === 'GET' && ruta === '/api/auth/existe') return [200, usuarios.has(String(q.get('email') ?? '').toLowerCase())]
  if (m === 'GET' && ruta === '/api/auth/me') return [200, publico(usuarioDe(req))]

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

  if (m === 'POST' && ruta === '/api/reservas') return [201, crearReserva(usuarioDe(req), cuerpo)]
  if (m === 'GET' && ruta === '/api/reservas/mias') {
    const u = usuarioDe(req)
    const propias = reservas.filter((r) => r.userId === u.id)
    return [200, propias.sort((a, b) => `${b.fecha}${b.hora}`.localeCompare(`${a.fecha}${a.hora}`)).map((r) => dto(r, false))]
  }
  const borrar = ruta.match(/^\/api\/reservas\/(\d+)$/)
  if (m === 'DELETE' && borrar) {
    const u = usuarioDe(req)
    const r = reservas.find((x) => x.id === Number(borrar[1]))
    if (!r) throw new ErrorApi(404, 'No encontramos esa reserva')
    const esDueno = r.userId === u.id
    if (!esDueno && u.role !== 'ADMIN') throw new ErrorApi(403, 'Esa reserva no es tuya')
    if (r.estado === 'CANCELADA') throw new ErrorApi(400, 'Esa reserva ya estaba cancelada')
    if (turnoPasado(r.fecha, r.hora)) throw new ErrorApi(400, 'No se puede cancelar una reserva que ya empezó')
    if (esDueno && !cancelable(r)) throw new ErrorApi(400, 'Solo puedes cancelar hasta 2 horas antes. Llama a la sede si necesitas cambiarla')
    r.estado = 'CANCELADA'
    return [200, dto(r, u.role === 'ADMIN')]
  }
  if (m === 'GET' && ruta === '/api/admin/agenda') {
    if (usuarioDe(req).role !== 'ADMIN') throw new ErrorApi(403, 'Solo el administrador puede ver la agenda')
    const fecha = q.get('fecha') ?? hoyEnLima()
    // La ocupación de relleno no tiene dueño, así que la agenda solo lista reservas reales.
    return [200, reservas.filter((r) => r.fecha === fecha && r.estado === 'CONFIRMADA')
      .sort((a, b) => a.canchaId - b.canchaId || a.hora - b.hora).map((r) => dto(r, true))]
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
