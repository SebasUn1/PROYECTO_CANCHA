import { describe, expect, it } from 'vitest'
import { alternarSeleccion, estaElegida } from './seleccion'

describe('alternarSeleccion', () => {
  it('la primera celda elige 1 hora', () => {
    expect(alternarSeleccion(null, 5, 17)).toEqual({ canchaId: 5, inicio: 17, duracion: 1 })
  })

  it('las horas pegadas amplían, hacia adelante y hacia atrás, hasta el tope', () => {
    let s = alternarSeleccion(null, 5, 17)
    s = alternarSeleccion(s, 5, 18)
    expect(s).toEqual({ canchaId: 5, inicio: 17, duracion: 2 })
    s = alternarSeleccion(s, 5, 16)
    expect(s).toEqual({ canchaId: 5, inicio: 16, duracion: 3 })
    // Ya son 3 (el tope): una hora más pegada empieza una selección nueva.
    expect(alternarSeleccion(s, 5, 19)).toEqual({ canchaId: 5, inicio: 19, duracion: 1 })
  })

  it('una hora que no toca, o de otra cancha, empieza una selección nueva', () => {
    const s = { canchaId: 5, inicio: 17, duracion: 1 }
    expect(alternarSeleccion(s, 5, 20)).toEqual({ canchaId: 5, inicio: 20, duracion: 1 })
    expect(alternarSeleccion(s, 6, 18)).toEqual({ canchaId: 6, inicio: 18, duracion: 1 })
  })

  it('tocar una hora elegida la quita', () => {
    expect(alternarSeleccion({ canchaId: 5, inicio: 17, duracion: 1 }, 5, 17)).toBeNull()
    const tres = { canchaId: 5, inicio: 17, duracion: 3 }
    expect(alternarSeleccion(tres, 5, 19)).toEqual({ canchaId: 5, inicio: 17, duracion: 2 })
    expect(alternarSeleccion(tres, 5, 17)).toEqual({ canchaId: 5, inicio: 18, duracion: 2 })
    expect(alternarSeleccion(tres, 5, 18)).toEqual({ canchaId: 5, inicio: 18, duracion: 1 })
  })

  it('estaElegida marca solo las horas de esa cancha dentro del rango', () => {
    const s = { canchaId: 5, inicio: 17, duracion: 2 }
    expect(estaElegida(s, 5, 17)).toBe(true)
    expect(estaElegida(s, 5, 18)).toBe(true)
    expect(estaElegida(s, 5, 19)).toBe(false)
    expect(estaElegida(s, 6, 17)).toBe(false)
    expect(estaElegida(null, 5, 17)).toBe(false)
  })
})
