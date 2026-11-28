/** Mensaje de carga o de error con su botón de reintento, para no repetirlo en cada página. */
export default function EstadoCarga({ cargando, error, onReintentar, textoCarga = 'Cargando…' }) {
  if (error) {
    return (
      <div className="estado-vacio" role="alert">
        <p className="error">{error}</p>
        {onReintentar && (
          <button type="button" className="boton secundario" onClick={onReintentar}>
            Reintentar
          </button>
        )}
      </div>
    )
  }
  if (cargando) return <p className="nota" role="status">{textoCarga}</p>
  return null
}
