import { describe, expect, it } from 'vitest'
import { duracionLegible, visorDeCancha } from './enVivo'

const reserva = (hora, duracion, cliente) => ({ hora, duracion, cliente })
// 13:00 a 16:00, 18:00 a 19:00 y 22:00 a 00:00
const dia = [reserva(22, 2, 'Rosa'), reserva(13, 3, 'Lucía'), reserva(18, 1, 'Renato')]
const min = (h, m = 0) => h * 60 + m

describe('visorDeCancha', () => {
  it('en medio de un turno: juega ese, el anterior y el siguiente salen de la lista', () => {
    const v = visorDeCancha(dia, min(14, 30))
    expect(v.ahora.r.cliente).toBe('Lucía')
    expect(v.anterior).toBeNull()
    expect(v.siguiente.r.cliente).toBe('Renato')
  })

  it('entre turnos nadie juega; el anterior es el último que terminó', () => {
    const v = visorDeCancha(dia, min(17))
    expect(v.ahora).toBeNull()
    expect(v.anterior.r.cliente).toBe('Lucía')
    expect(v.siguiente.r.cliente).toBe('Renato')
  })

  it('un turno que termina a la hora exacta ya no está jugando, y el que empieza ya sí', () => {
    expect(visorDeCancha(dia, min(16)).ahora).toBeNull()
    expect(visorDeCancha(dia, min(18)).ahora.r.cliente).toBe('Renato')
  })

  it('el último turno del día (hasta medianoche) y sin más después', () => {
    const v = visorDeCancha(dia, min(23))
    expect(v.ahora.r.cliente).toBe('Rosa')
    expect(v.anterior.r.cliente).toBe('Renato')
    expect(v.siguiente).toBeNull()
  })

  it('una cancha sin reservas no tiene nada', () => {
    expect(visorDeCancha([], min(12))).toEqual({ ahora: null, anterior: null, siguiente: null })
  })
})

describe('duracionLegible', () => {
  it('dice minutos y horas', () => {
    expect(duracionLegible(45)).toBe('45 min')
    expect(duracionLegible(60)).toBe('1 h')
    expect(duracionLegible(75)).toBe('1 h 15 min')
  })
})
