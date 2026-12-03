import { describe, expect, it } from 'vitest'
import { etiquetaDeporte } from './deporte'

describe('etiquetaDeporte', () => {
  it('nombra el deporte y, si falta, asume fútbol', () => {
    expect(etiquetaDeporte('VOLEY')).toBe('Vóley')
    expect(etiquetaDeporte('FUTBOL')).toBe('Fútbol')
    expect(etiquetaDeporte('EVENTO')).toBe('Evento')
    expect(etiquetaDeporte(undefined)).toBe('Fútbol')
  })
})
