/** Lo que cuesta alquilar una cancha `duracion` horas desde `hora`, con la tarifa de día o de noche. */
export function tarifaTotal(cancha, sede, hora, duracion) {
  let total = 0
  for (let h = hora; h < hora + duracion; h++) {
    total += Number(h >= sede.horaNoche ? cancha.precioNoche : cancha.precioDia)
  }
  return total
}
