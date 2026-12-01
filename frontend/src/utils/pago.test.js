import { describe, expect, it } from 'vitest'
import { enlaceWhatsApp, etiquetaEstado, horaLima, numeroWhatsApp } from './pago'

describe('numeroWhatsApp', () => {
  it('deja solo dígitos y agrega el código de Perú si faltaba', () => {
    expect(numeroWhatsApp('+51 900 000 001')).toBe('51900000001')
    expect(numeroWhatsApp('980650752')).toBe('51980650752')
  })

  it('sin número devuelve texto vacío', () => {
    expect(numeroWhatsApp(null)).toBe('')
    expect(numeroWhatsApp('')).toBe('')
  })
})

describe('enlaceWhatsApp', () => {
  const reserva = {
    sedeTelefono: '+51 900 000 001', codigo: 'RES-ABCD2345', canchaNombre: 'Cancha 5',
    fecha: '2026-11-29', hora: 22, duracion: 1,
  }

  it('abre el chat de la sede con el código en el mensaje', () => {
    const url = enlaceWhatsApp(reserva)
    expect(url.startsWith('https://wa.me/51900000001?text=')).toBe(true)
    expect(decodeURIComponent(url.split('text=')[1])).toContain('RES-ABCD2345')
  })

  it('sin teléfono de sede no hay enlace', () => {
    expect(enlaceWhatsApp({ ...reserva, sedeTelefono: null })).toBe('')
  })
})

describe('horaLima', () => {
  it('muestra la hora de Lima (UTC-5), no la del navegador', () => {
    expect(horaLima('2026-11-29T20:30:00Z')).toBe('15:30')
  })
})

describe('etiquetaEstado', () => {
  it('nombra cada estado', () => {
    expect(etiquetaEstado({ estado: 'PENDIENTE' })).toBe('Por pagar')
    expect(etiquetaEstado({ estado: 'EXPIRADA' })).toBe('Vencida')
    expect(etiquetaEstado({ estado: 'CANCELADA' })).toBe('Anulada')
    expect(etiquetaEstado({ estado: 'CONFIRMADA', pasada: false })).toBe('Pagado')
    expect(etiquetaEstado({ estado: 'CONFIRMADA', pasada: true })).toBe('Pagado')
  })
})
