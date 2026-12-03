import { describe, expect, it } from 'vitest'
import { tarifaTotal } from './precio'

const sede = { horaNoche: 18 }
const cancha = { precioDia: '80.00', precioNoche: '130.00' }

describe('tarifaTotal', () => {
  it('suma cada hora con su tarifa: de día hasta las 17 y de noche desde las 18', () => {
    expect(tarifaTotal(cancha, sede, 10, 1)).toBe(80)
    expect(tarifaTotal(cancha, sede, 17, 2)).toBe(210) // 17:00 de día + 18:00 de noche
    expect(tarifaTotal(cancha, sede, 20, 3)).toBe(390)
  })
})
