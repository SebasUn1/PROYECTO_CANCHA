/**
 * Esquema de una cancha vista desde arriba. El tamaño insinúa el formato: F5 es la
 * más chica y F7 la más grande, igual que en la realidad. Es decorativo (el texto de
 * al lado ya dice el formato), por eso va oculto para lectores de pantalla.
 */
const MEDIDAS = {
  F5: { ancho: 150, alto: 96 },
  F6: { ancho: 176, alto: 108 },
  F7: { ancho: 200, alto: 120 },
}

export default function CanchaDibujo({ tipo = 'F7', className = '' }) {
  const { ancho, alto } = MEDIDAS[tipo] ?? MEDIDAS.F7
  const x = (208 - ancho) / 2
  const y = (128 - alto) / 2
  const cx = x + ancho / 2
  const cy = y + alto / 2
  const areaAncho = ancho * 0.16
  const areaAlto = alto * 0.52
  const arcoAlto = alto * 0.2

  return (
    <svg viewBox="0 0 208 128" className={`dibujo-cancha ${className}`} aria-hidden="true">
      <rect x={x} y={y} width={ancho} height={alto} rx="3" className="dibujo-cesped" />
      <g className="dibujo-lineas">
        <rect x={x} y={y} width={ancho} height={alto} rx="3" />
        <line x1={cx} y1={y} x2={cx} y2={y + alto} />
        <circle cx={cx} cy={cy} r={alto * 0.16} />
        <circle cx={cx} cy={cy} r="1.8" className="dibujo-punto" />
        <rect x={x} y={cy - areaAlto / 2} width={areaAncho} height={areaAlto} />
        <rect x={x + ancho - areaAncho} y={cy - areaAlto / 2} width={areaAncho} height={areaAlto} />
        <rect x={x - 5} y={cy - arcoAlto / 2} width="5" height={arcoAlto} />
        <rect x={x + ancho} y={cy - arcoAlto / 2} width="5" height={arcoAlto} />
      </g>
    </svg>
  )
}
