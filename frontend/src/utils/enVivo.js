/**
 * Quién juega, quién jugó antes y quién juega después en una cancha, según la hora de Lima.
 * Recibe las reservas de UNA cancha de UN día (la agenda ya excluye canceladas y vencidas) y
 * `minutos`, los minutos desde medianoche. Las reservas de una cancha no se superponen: el
 * índice único de la base lo impide, así que "la anterior" es la que terminó más tarde.
 */
export function visorDeCancha(filas, minutos) {
  const turnos = filas
    .map((r) => ({ r, inicio: r.hora * 60, fin: (r.hora + r.duracion) * 60 }))
    .sort((a, b) => a.inicio - b.inicio)
  return {
    ahora: turnos.find((t) => t.inicio <= minutos && minutos < t.fin) ?? null,
    anterior: turnos.filter((t) => t.fin <= minutos).at(-1) ?? null,
    siguiente: turnos.find((t) => t.inicio > minutos) ?? null,
  }
}

/** "45 min", "1 h" o "1 h 15 min". */
export function duracionLegible(minutos) {
  const m = Math.max(0, Math.round(minutos))
  const h = Math.floor(m / 60)
  const resto = m % 60
  if (h === 0) return `${resto} min`
  return resto === 0 ? `${h} h` : `${h} h ${resto} min`
}
