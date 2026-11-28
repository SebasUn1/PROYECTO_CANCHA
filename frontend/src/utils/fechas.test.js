import { describe, expect, it } from 'vitest'
import {
  diasDesde,
  fechaCorta,
  formatoHora,
  hoyEnLima,
  partesDeDia,
  rangoHora,
  soles,
  sumarDias,
} from './fechas'

describe('fechas', () => {
  it('toma el día de Lima aunque en UTC ya sea el siguiente', () => {
    // 02:30 UTC del 29 son las 21:30 del 28 en Lima (UTC-5).
    expect(hoyEnLima(new Date('2026-11-29T02:30:00Z'))).toBe('2026-11-28')
  })

  it('suma días cruzando fin de mes y de año', () => {
    expect(sumarDias('2026-11-28', 3)).toBe('2026-12-01')
    expect(sumarDias('2026-12-31', 1)).toBe('2027-01-01')
    expect(sumarDias('2026-03-01', -1)).toBe('2026-02-28')
  })

  it('arma una tira de días consecutivos', () => {
    expect(diasDesde('2026-11-29', 3)).toEqual(['2026-11-29', '2026-11-30', '2026-12-01'])
  })

  it('marca hoy y mañana, y el resto lleva su día de la semana', () => {
    expect(partesDeDia('2026-11-28', '2026-11-28').relativo).toBe('Hoy')
    expect(partesDeDia('2026-11-29', '2026-11-28').relativo).toBe('Mañana')
    expect(partesDeDia('2026-11-30', '2026-11-28')).toMatchObject({ diaSemana: 'lun', numero: 30, mes: 'nov' })
  })

  it('da formato corto a la fecha', () => {
    expect(fechaCorta('2026-11-28')).toBe('Sáb 28 nov')
  })

  it('formatea horas, rangos y precios', () => {
    expect(formatoHora(8)).toBe('08:00')
    expect(rangoHora(23)).toBe('23:00 a 00:00')
    expect(soles(110)).toBe('S/ 110')
    expect(soles('55.50')).toBe('S/ 55.50')
  })
})

describe('reservas de varias horas', () => {
  it('rangoHora corre el fin según la duración', () => {
    expect(rangoHora(21)).toBe('21:00 a 22:00')
    expect(rangoHora(21, 3)).toBe('21:00 a 00:00')
    expect(rangoHora(17, 2)).toBe('17:00 a 19:00')
  })
})
