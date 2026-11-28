import { useState } from 'react'
import CanchaDibujo from './CanchaDibujo'

/**
 * Foto de una sede. Las fotos viven en `public/sedes/<slug>.jpg` (ver el LEEME de esa
 * carpeta): así se agregan o cambian sin tocar código ni la base de datos. Si la foto
 * todavía no existe se dibuja la cancha en esquema, para que la página nunca quede rota.
 */
export default function FotoSede({ sede, className = '', tipo = 'F7' }) {
  const [fallo, setFallo] = useState(false)

  if (fallo) {
    return (
      <div className={`foto-sede foto-sede-vacia ${className}`}>
        <CanchaDibujo tipo={tipo} />
      </div>
    )
  }
  return (
    <img
      className={`foto-sede ${className}`}
      src={`/sedes/${sede.slug}.jpg`}
      alt={`Cancha sintética de ${sede.nombre}, ${sede.distrito}`}
      loading="lazy"
      onError={() => setFallo(true)}
    />
  )
}
