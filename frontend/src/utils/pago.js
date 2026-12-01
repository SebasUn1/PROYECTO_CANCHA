import { rangoHora } from './fechas'

/**
 * Minutos que tiene el cliente para mandar su comprobante antes de que el horario se libere.
 * Debe coincidir con `app.reserva.minutos-pago` del backend (por defecto 120): el servidor es
 * quien vence la reserva; esto solo es para decírselo al cliente antes de reservar.
 */
export const MINUTOS_PAGO = 120

/**
 * El número de WhatsApp de una sede, solo dígitos y con el código de Perú. La sede lo guarda
 * como lo escribe la gente ("+51 900 000 001" o "900000001"), y wa.me exige el formato largo.
 */
export function numeroWhatsApp(telefono) {
  const digitos = String(telefono ?? '').replace(/\D/g, '')
  if (!digitos) return ''
  return digitos.length === 9 ? `51${digitos}` : digitos
}

/** Enlace que abre WhatsApp con el mensaje del comprobante ya escrito; '' si la sede no tiene número. */
export function enlaceWhatsApp(reserva) {
  const numero = numeroWhatsApp(reserva.sedeTelefono)
  if (!numero) return ''
  const [, mes, dia] = reserva.fecha.split('-').map(Number)
  const texto = `Hola, te envío el comprobante de pago de mi reserva ${reserva.codigo} `
    + `(${reserva.canchaNombre}, ${dia}/${mes}, ${rangoHora(reserva.hora, reserva.duracion)}).`
  return `https://wa.me/${numero}?text=${encodeURIComponent(texto)}`
}

/** "15:30", la hora de Lima de un instante ISO (hasta cuándo se espera el pago). */
export function horaLima(instante) {
  return new Intl.DateTimeFormat('es-PE', {
    timeZone: 'America/Lima', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
  }).format(new Date(instante))
}

/** Cómo se llama el estado de una reserva en pantalla. */
export function etiquetaEstado(reserva) {
  if (reserva.estado === 'CANCELADA') return 'Anulada'
  if (reserva.estado === 'EXPIRADA') return 'Vencida'
  if (reserva.estado === 'PENDIENTE') return 'Por pagar'
  return 'Pagado'
}
